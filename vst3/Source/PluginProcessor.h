#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#ifdef COWRACK_NATIVE_CORE
#include "cowrack/RackGraph.h"
#else
#include "JvmBridge.h"
#endif

class CowRackAudioProcessor : public juce::AudioProcessor {
public:
    CowRackAudioProcessor();
    ~CowRackAudioProcessor() override = default;

    void prepareToPlay(double sampleRate, int samplesPerBlock) override;
    void releaseResources() override;

    bool isBusesLayoutSupported(const BusesLayout& layouts) const override;
    void processBlock(juce::AudioBuffer<float>&, juce::MidiBuffer&) override;

    juce::AudioProcessorEditor* createEditor() override;
    bool hasEditor() const override { return true; }

    const juce::String getName() const override { return JucePlugin_Name; }
    bool acceptsMidi() const override { return true; }
    bool producesMidi() const override { return false; }
    bool isMidiEffect() const override { return false; }
    double getTailLengthSeconds() const override { return 0.5; }

    int getNumPrograms() override;
    int getCurrentProgram() override;
    void setCurrentProgram(int index) override;
    const juce::String getProgramName(int index) override;
    void changeProgramName(int, const juce::String&) override {}

    void getStateInformation(juce::MemoryBlock& destData) override;
    void setStateInformation(const void* data, int sizeInBytes) override;

    juce::AudioProcessorValueTreeState apvts;
#ifndef COWRACK_NATIVE_CORE
    JvmBridge& jvmBridge() { return bridge_; }
#else
    cowrack::RackGraph& nativeGraph() { return nativeGraph_; }
#endif

private:
    static juce::AudioProcessorValueTreeState::ParameterLayout createParameterLayout();
    std::string findLibDir() const;

#ifdef COWRACK_NATIVE_CORE
    cowrack::RackGraph nativeGraph_;
    double sampleRate_ = 48000.0;
#else
    JvmBridge bridge_;
#endif
    int lastPreset_ = -1;
    bool lastPlay_ = false;
    bool lastMute_ = false;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR(CowRackAudioProcessor)
};
