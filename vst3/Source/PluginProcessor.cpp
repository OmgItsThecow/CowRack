#include "PluginProcessor.h"
#include "PluginEditor.h"
#include "FactoryPresets.h"
#include "cowrack/PatchJson.h"

#include <algorithm>

CowRackAudioProcessor::CowRackAudioProcessor()
    : AudioProcessor(BusesProperties()
          .withOutput("Output", juce::AudioChannelSet::stereo(), true)),
      apvts(*this, nullptr, "Parameters", createParameterLayout()) {
    const juce::SpinLock::ScopedLockType lock(graphLock_);
    loadFactoryPresetLocked(0);
}

juce::AudioProcessorValueTreeState::ParameterLayout CowRackAudioProcessor::createParameterLayout() {
    std::vector<std::unique_ptr<juce::RangedAudioParameter>> params;
    params.push_back(std::make_unique<juce::AudioParameterInt>(
        juce::ParameterID("preset", 1), "Preset", 0,
        static_cast<int>(cowrack_vst3::kFactoryPresets.size()) - 1, 0));
    params.push_back(std::make_unique<juce::AudioParameterBool>(
        juce::ParameterID("play", 1), "Play", true));
    params.push_back(std::make_unique<juce::AudioParameterBool>(
        juce::ParameterID("mute", 1), "Mute", false));
    params.push_back(std::make_unique<juce::AudioParameterFloat>(
        juce::ParameterID("gain", 1), "Output Gain",
        juce::NormalisableRange<float>(0.0f, 2.0f, 0.01f), 1.0f));
    params.push_back(std::make_unique<juce::AudioParameterFloat>(
        juce::ParameterID("morph", 1), "Scene Morph A-B",
        juce::NormalisableRange<float>(0.0f, 1.0f, 0.001f), 0.0f));
    return { params.begin(), params.end() };
}

void CowRackAudioProcessor::loadFactoryPresetLocked(int index) {
    const int clamped = std::clamp(index, 0, static_cast<int>(cowrack_vst3::kFactoryPresets.size()) - 1);
    const auto& preset = cowrack_vst3::kFactoryPresets[static_cast<size_t>(clamped)];
    const auto res = cowrack::loadPatchFromJson(preset.json, nativeGraph_);
    if (res.ok) {
        currentPatchName_ = res.patchName.empty() ? std::string(preset.name) : res.patchName;
        patchBpm_ = res.bpm;
        activeBpm_.store(patchBpm_, std::memory_order_relaxed);
        moduleCount_.store(static_cast<int>(nativeGraph_.moduleCount()), std::memory_order_relaxed);
        cableCount_.store(static_cast<int>(nativeGraph_.cableCount()), std::memory_order_relaxed);
        // Auto-capture initial state as Scene A so morphing works immediately once Scene B is captured.
        nativeGraph_.captureScene(0, "Scene A");
        lastPreset_ = clamped;
    }
}

bool CowRackAudioProcessor::loadPatchJson(const std::string& json, std::string* outError) {
    const juce::SpinLock::ScopedLockType lock(graphLock_);
    const auto res = cowrack::loadPatchFromJson(json, nativeGraph_);
    if (!res.ok) {
        if (outError) *outError = res.error;
        return false;
    }
    currentPatchName_ = res.patchName.empty() ? "Custom Patch" : res.patchName;
    patchBpm_ = res.bpm;
    activeBpm_.store(patchBpm_, std::memory_order_relaxed);
    moduleCount_.store(static_cast<int>(nativeGraph_.moduleCount()), std::memory_order_relaxed);
    cableCount_.store(static_cast<int>(nativeGraph_.cableCount()), std::memory_order_relaxed);
    if (!nativeGraph_.hasScene(0)) {
        nativeGraph_.captureScene(0, "Scene A");
    }
    return true;
}

std::string CowRackAudioProcessor::exportPatchJson() const {
    const juce::SpinLock::ScopedLockType lock(graphLock_);
    return cowrack::savePatchToJson(nativeGraph_, currentPatchName_, patchBpm_);
}

void CowRackAudioProcessor::captureSceneSlot(int slot) {
    const juce::SpinLock::ScopedLockType lock(graphLock_);
    nativeGraph_.captureScene(slot, slot == 0 ? "Scene A" : "Scene B");
    lastMorph_ = -1.0f;
}

juce::String CowRackAudioProcessor::getPatchName() const {
    const juce::SpinLock::ScopedLockType lock(graphLock_);
    return juce::String(currentPatchName_);
}

void CowRackAudioProcessor::prepareToPlay(double sampleRate, int samplesPerBlock) {
    sampleRate_.store(sampleRate > 0.0 ? sampleRate : 48000.0, std::memory_order_relaxed);
    const juce::SpinLock::ScopedLockType lock(graphLock_);
    nativeGraph_.reset();
    juce::ignoreUnused(samplesPerBlock);
}

void CowRackAudioProcessor::releaseResources() {}

bool CowRackAudioProcessor::isBusesLayoutSupported(const BusesLayout& layouts) const {
    return layouts.getMainOutputChannelSet() == juce::AudioChannelSet::stereo();
}

void CowRackAudioProcessor::processBlock(juce::AudioBuffer<float>& buffer, juce::MidiBuffer& midiMessages) {
    juce::ScopedNoDenormals noDenormals;
    buffer.clear();

    const int numSamples = buffer.getNumSamples();
    if (buffer.getNumChannels() < 2 || numSamples <= 0) return;

    const bool playParam = apvts.getRawParameterValue("play")->load() >= 0.5f;
    const bool mute = apvts.getRawParameterValue("mute")->load() >= 0.5f;
    const float gain = apvts.getRawParameterValue("gain")->load();
    const float morph = apvts.getRawParameterValue("morph")->load();
    const int preset = static_cast<int>(apvts.getRawParameterValue("preset")->load());

    // Never block the DAW real-time audio thread if the UI is loading a patch.
    const juce::SpinLock::ScopedTryLockType tryLock(graphLock_);
    if (!tryLock.isLocked()) return;

    if (preset != lastPreset_) {
        loadFactoryPresetLocked(preset);
    }

    if (std::fabs(morph - lastMorph_) > 1e-5f) {
        lastMorph_ = morph;
        if (nativeGraph_.hasScene(0) && nativeGraph_.hasScene(1)) {
            nativeGraph_.applySceneMorph(0, 1, morph);
        }
    }

    // Sync tempo & transport with DAW PlayHead when available.
    float bpm = patchBpm_;
    bool playing = playParam;
    if (auto* ph = getPlayHead()) {
        if (const auto pos = ph->getPosition()) {
            if (const auto hostBpm = pos->getBpm(); hostBpm.hasValue() && *hostBpm > 20.0) {
                bpm = static_cast<float>(*hostBpm);
            }
            if (pos->getIsPlaying()) {
                playing = true;
            }
        }
    }
    activeBpm_.store(bpm, std::memory_order_relaxed);

    const float sr = static_cast<float>(sampleRate_.load(std::memory_order_relaxed));
    float* outL = buffer.getWritePointer(0);
    float* outR = buffer.getWritePointer(1);

    // Sample-accurate MIDI event chunking across the audio block.
    int currentSample = 0;
    for (const auto metadata : midiMessages) {
        const int eventPos = std::clamp(metadata.samplePosition, currentSample, numSamples);
        if (eventPos > currentSample && !mute) {
            nativeGraph_.renderBlock(outL + currentSample, outR + currentSample,
                                     eventPos - currentSample, sr, bpm, playing);
        }
        currentSample = eventPos;

        const auto msg = metadata.getMessage();
        if (msg.isNoteOn()) {
            nativeGraph_.noteOn(msg.getNoteNumber(), msg.getFloatVelocity());
        } else if (msg.isNoteOff()) {
            nativeGraph_.noteOff(msg.getNoteNumber());
        } else if (msg.isAllNotesOff() || msg.isAllSoundOff()) {
            nativeGraph_.reset();
        }
    }

    if (currentSample < numSamples && !mute) {
        nativeGraph_.renderBlock(outL + currentSample, outR + currentSample,
                                 numSamples - currentSample, sr, bpm, playing);
    }

    if (!mute && std::fabs(gain - 1.0f) > 1e-5f) {
        buffer.applyGain(gain);
    }
}

int CowRackAudioProcessor::getNumPrograms() {
    return static_cast<int>(cowrack_vst3::kFactoryPresets.size());
}

int CowRackAudioProcessor::getCurrentProgram() {
    return static_cast<int>(apvts.getRawParameterValue("preset")->load());
}

void CowRackAudioProcessor::setCurrentProgram(int index) {
    if (auto* p = apvts.getParameter("preset")) {
        p->setValueNotifyingHost(p->convertTo0to1(static_cast<float>(index)));
    }
}

const juce::String CowRackAudioProcessor::getProgramName(int index) {
    if (index >= 0 && index < static_cast<int>(cowrack_vst3::kFactoryPresets.size())) {
        return juce::String(std::string(cowrack_vst3::kFactoryPresets[static_cast<size_t>(index)].name));
    }
    return "Preset " + juce::String(index + 1);
}

void CowRackAudioProcessor::getStateInformation(juce::MemoryBlock& destData) {
    auto state = apvts.copyState();
    state.setProperty("patchJson", juce::String(exportPatchJson()), nullptr);
    std::unique_ptr<juce::XmlElement> xml(state.createXml());
    copyXmlToBinary(*xml, destData);
}

void CowRackAudioProcessor::setStateInformation(const void* data, int sizeInBytes) {
    std::unique_ptr<juce::XmlElement> xmlState(getXmlFromBinary(data, sizeInBytes));
    if (xmlState && xmlState->hasTagName(apvts.state.getType())) {
        auto tree = juce::ValueTree::fromXml(*xmlState);
        const juce::String savedJson = tree.getProperty("patchJson", "").toString();
        apvts.replaceState(tree);
        if (savedJson.isNotEmpty()) {
            loadPatchJson(savedJson.toStdString());
            lastPreset_ = getCurrentProgram();
        }
    }
}

juce::AudioProcessorEditor* CowRackAudioProcessor::createEditor() {
    return new CowRackAudioProcessorEditor(*this);
}

juce::AudioProcessor* JUCE_CALLTYPE createPluginFilter() {
    return new CowRackAudioProcessor();
}
