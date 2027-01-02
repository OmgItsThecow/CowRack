#include "PluginProcessor.h"
#include "PluginEditor.h"
#ifdef COWRACK_NATIVE_CORE
#include "cowrack/PatchJson.h"
#endif

CowRackAudioProcessor::CowRackAudioProcessor()
    : AudioProcessor(BusesProperties()
          .withOutput("Output", juce::AudioChannelSet::stereo(), true)),
      apvts(*this, nullptr, "Parameters", createParameterLayout()) {
#ifdef COWRACK_NATIVE_CORE
    static constexpr const char* kDefaultPatch = R"JSON({
        "name": "Native Supersaw FX",
        "bpm": 128.0,
        "modules": [
            { "id": "midi1", "type": "MIDI_POLY" },
            { "id": "saw1", "type": "SUPERSAW", "params": { "0": 7.0, "1": 0.55, "2": 0.85 } },
            { "id": "vcf1", "type": "VCF", "params": { "0": 1600.0, "1": 0.3 } },
            { "id": "dly1", "type": "FX_DLY1", "params": { "0": 240.0, "1": 360.0, "2": 0.42, "5": 0.3 } },
            { "id": "rvb1", "type": "FX_RVB1", "params": { "0": 0.78, "1": 0.3, "3": 0.28 } },
            { "id": "out1", "type": "OUT", "params": { "0": 0.75 } }
        ],
        "cables": [
            { "from": "midi1", "fromPort": 0, "to": "saw1", "toPort": 0 },
            { "from": "saw1", "fromPort": 0, "to": "vcf1", "toPort": 0 },
            { "from": "vcf1", "fromPort": 0, "to": "dly1", "toPort": 0 },
            { "from": "dly1", "fromPort": 0, "to": "rvb1", "toPort": 0 },
            { "from": "dly1", "fromPort": 1, "to": "rvb1", "toPort": 1 },
            { "from": "rvb1", "fromPort": 0, "to": "out1", "toPort": 0 },
            { "from": "rvb1", "fromPort": 1, "to": "out1", "toPort": 1 }
        ]
    })JSON";
    cowrack::loadPatchFromJson(kDefaultPatch, nativeGraph_);
#else
    bridge_.ensureInitialized(findLibDir());
#endif
}

juce::AudioProcessorValueTreeState::ParameterLayout CowRackAudioProcessor::createParameterLayout() {
    std::vector<std::unique_ptr<juce::RangedAudioParameter>> params;
    params.push_back(std::make_unique<juce::AudioParameterInt>(
        juce::ParameterID("preset", 1), "Preset", 0, 7, 0));
    params.push_back(std::make_unique<juce::AudioParameterBool>(
        juce::ParameterID("play", 1), "Play", false));
    params.push_back(std::make_unique<juce::AudioParameterBool>(
        juce::ParameterID("mute", 1), "Mute", false));
    params.push_back(std::make_unique<juce::AudioParameterFloat>(
        juce::ParameterID("gain", 1), "Output Gain",
        juce::NormalisableRange<float>(0.0f, 2.0f, 0.01f), 1.0f));
    return { params.begin(), params.end() };
}

std::string CowRackAudioProcessor::findLibDir() const {
    auto modFile = juce::File::getSpecialLocation(juce::File::currentExecutableFile);
    // Inside CowRack Modular Synth.vst3/Contents/x86_64-win/CowRack Modular Synth.vst3
    auto resLib = modFile.getParentDirectory().getParentDirectory().getChildFile("Resources").getChildFile("lib");
    if (resLib.isDirectory()) return resLib.getFullPathName().toStdString();
    auto sibling = modFile.getParentDirectory().getChildFile("lib");
    if (sibling.isDirectory()) return sibling.getFullPathName().toStdString();
    return resLib.getFullPathName().toStdString();
}

void CowRackAudioProcessor::prepareToPlay(double sampleRate, int samplesPerBlock) {
#ifdef COWRACK_NATIVE_CORE
    sampleRate_ = sampleRate > 0.0 ? sampleRate : 48000.0;
    nativeGraph_.reset();
    juce::ignoreUnused(samplesPerBlock);
#else
    juce::ignoreUnused(sampleRate);
    bridge_.ensureInitialized(findLibDir());
    bridge_.prepare(juce::jmax(128, samplesPerBlock));
#endif
}

void CowRackAudioProcessor::releaseResources() {}

bool CowRackAudioProcessor::isBusesLayoutSupported(const BusesLayout& layouts) const {
    return layouts.getMainOutputChannelSet() == juce::AudioChannelSet::stereo();
}

void CowRackAudioProcessor::processBlock(juce::AudioBuffer<float>& buffer, juce::MidiBuffer& midiMessages) {
    juce::ScopedNoDenormals noDenormals;
    buffer.clear();

    bool play = apvts.getRawParameterValue("play")->load() >= 0.5f;
    bool mute = apvts.getRawParameterValue("mute")->load() >= 0.5f;
    float gain = apvts.getRawParameterValue("gain")->load();

#ifdef COWRACK_NATIVE_CORE
    for (const auto metadata : midiMessages) {
        auto msg = metadata.getMessage();
        if (msg.isNoteOn()) {
            nativeGraph_.noteOn(msg.getNoteNumber(), msg.getFloatVelocity());
        } else if (msg.isNoteOff()) {
            nativeGraph_.noteOff(msg.getNoteNumber());
        } else if (msg.isAllNotesOff() || msg.isAllSoundOff()) {
            nativeGraph_.reset();
        }
    }
    if (mute) return;
    int numSamples = buffer.getNumSamples();
    if (buffer.getNumChannels() >= 2 && numSamples > 0) {
        nativeGraph_.renderBlock(
            buffer.getWritePointer(0),
            buffer.getWritePointer(1),
            numSamples,
            static_cast<float>(sampleRate_),
            128.0f,
            play
        );
        if (gain != 1.0f) {
            buffer.applyGain(gain);
        }
    }
#else
    if (!bridge_.isReady()) return;

    int preset = static_cast<int>(apvts.getRawParameterValue("preset")->load());

    if (preset != lastPreset_) { lastPreset_ = preset; bridge_.loadPreset(preset); }
    if (play != lastPlay_) { lastPlay_ = play; bridge_.setPlaying(play); }
    if (mute != lastMute_) { lastMute_ = mute; bridge_.setMuted(mute); }

    for (const auto metadata : midiMessages) {
        auto msg = metadata.getMessage();
        int ch = juce::jlimit(0, 15, msg.getChannel() - 1);
        if (msg.isNoteOn()) {
            bridge_.noteOn(ch, msg.getNoteNumber(), msg.getFloatVelocity());
        } else if (msg.isNoteOff()) {
            bridge_.noteOff(ch, msg.getNoteNumber());
        } else if (msg.isController()) {
            bridge_.controlChange(ch, msg.getControllerNumber(), msg.getControllerValue() / 127.0f);
        } else if (msg.isPitchWheel()) {
            bridge_.pitchBend((msg.getPitchWheelValue() - 8192) / 8192.0f);
        }
    }

    int numSamples = buffer.getNumSamples();
    if (buffer.getNumChannels() >= 2 && numSamples > 0) {
        float* outL = buffer.getWritePointer(0);
        float* outR = buffer.getWritePointer(1);
        bridge_.processBlock(outL, outR, numSamples);
        if (gain != 1.0f) {
            buffer.applyGain(gain);
        }
    }
#endif
}

int CowRackAudioProcessor::getNumPrograms() {
#ifdef COWRACK_NATIVE_CORE
    return 1;
#else
    int c = bridge_.presetCount();
    return c > 0 ? c : 8;
#endif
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
#ifdef COWRACK_NATIVE_CORE
    juce::ignoreUnused(index);
    return "Native Supersaw FX";
#else
    auto names = bridge_.presetNames();
    if (index >= 0 && index < static_cast<int>(names.size())) return names[static_cast<size_t>(index)];
    return "Preset " + juce::String(index + 1);
#endif
}

void CowRackAudioProcessor::getStateInformation(juce::MemoryBlock& destData) {
    auto state = apvts.copyState();
    std::unique_ptr<juce::XmlElement> xml(state.createXml());
    copyXmlToBinary(*xml, destData);
}

void CowRackAudioProcessor::setStateInformation(const void* data, int sizeInBytes) {
    std::unique_ptr<juce::XmlElement> xmlState(getXmlFromBinary(data, sizeInBytes));
    if (xmlState && xmlState->hasTagName(apvts.state.getType())) {
        apvts.replaceState(juce::ValueTree::fromXml(*xmlState));
    }
}

juce::AudioProcessorEditor* CowRackAudioProcessor::createEditor() {
    return new CowRackAudioProcessorEditor(*this);
}

juce::AudioProcessor* JUCE_CALLTYPE createPluginFilter() {
    return new CowRackAudioProcessor();
}
