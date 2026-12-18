#include "PluginProcessor.h"
#include "PluginEditor.h"

CowRackAudioProcessor::CowRackAudioProcessor()
    : AudioProcessor(BusesProperties()
          .withOutput("Output", juce::AudioChannelSet::stereo(), true)),
      apvts(*this, nullptr, "Parameters", createParameterLayout()) {
    bridge_.ensureInitialized(findLibDir());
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

void CowRackAudioProcessor::prepareToPlay(double, int samplesPerBlock) {
    bridge_.ensureInitialized(findLibDir());
    bridge_.prepare(juce::jmax(128, samplesPerBlock));
}

void CowRackAudioProcessor::releaseResources() {}

bool CowRackAudioProcessor::isBusesLayoutSupported(const BusesLayout& layouts) const {
    return layouts.getMainOutputChannelSet() == juce::AudioChannelSet::stereo();
}

void CowRackAudioProcessor::processBlock(juce::AudioBuffer<float>& buffer, juce::MidiBuffer& midiMessages) {
    juce::ScopedNoDenormals noDenormals;
    buffer.clear();

    if (!bridge_.isReady()) return;

    int preset = static_cast<int>(apvts.getRawParameterValue("preset")->load());
    bool play = apvts.getRawParameterValue("play")->load() >= 0.5f;
    bool mute = apvts.getRawParameterValue("mute")->load() >= 0.5f;
    float gain = apvts.getRawParameterValue("gain")->load();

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
}

int CowRackAudioProcessor::getNumPrograms() {
    int c = bridge_.presetCount();
    return c > 0 ? c : 8;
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
    auto names = bridge_.presetNames();
    if (index >= 0 && index < static_cast<int>(names.size())) return names[static_cast<size_t>(index)];
    return "Preset " + juce::String(index + 1);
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
