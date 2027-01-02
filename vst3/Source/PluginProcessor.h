#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "cowrack/RackGraph.h"

#include <atomic>
#include <string>

class CowRackAudioProcessor : public juce::AudioProcessor {
public:
    CowRackAudioProcessor();
    ~CowRackAudioProcessor() override = default;

    void prepareToPlay(double sampleRate, int samplesPerBlock) override;
    void releaseResources() override;

    bool isBusesLayoutSupported(const BusesLayout& layouts) const override;
    using juce::AudioProcessor::processBlock;
    void processBlock(juce::AudioBuffer<float>&, juce::MidiBuffer&) override;

    juce::AudioProcessorEditor* createEditor() override;
    bool hasEditor() const override { return true; }

    const juce::String getName() const override { return JucePlugin_Name; }
    bool acceptsMidi() const override { return true; }
    bool producesMidi() const override { return false; }
    bool isMidiEffect() const override { return false; }
    double getTailLengthSeconds() const override { return 1.5; }

    int getNumPrograms() override;
    int getCurrentProgram() override;
    void setCurrentProgram(int index) override;
    const juce::String getProgramName(int index) override;
    void changeProgramName(int, const juce::String&) override {}

    void getStateInformation(juce::MemoryBlock& destData) override;
    void setStateInformation(const void* data, int sizeInBytes) override;

    /** Load/export full .cowrack JSON patches from the UI or DAW state. */
    bool loadPatchJson(const std::string& json, std::string* outError = nullptr);
    std::string exportPatchJson() const;

    /** Scene Snapshots (A=0, B=1) for DAW-automatable A<->B morphing. */
    void captureSceneSlot(int slot);

    /** Lock-free telemetry for the JUCE editor. */
    float getPeakL() const { return nativeGraph_.lastPeakL(); }
    float getPeakR() const { return nativeGraph_.lastPeakR(); }
    int getModuleCount() const { return moduleCount_.load(std::memory_order_relaxed); }
    int getCableCount() const { return cableCount_.load(std::memory_order_relaxed); }
    double getCurrentSampleRate() const { return sampleRate_.load(std::memory_order_relaxed); }
    float getActiveBpm() const { return activeBpm_.load(std::memory_order_relaxed); }
    juce::String getPatchName() const;

    juce::AudioProcessorValueTreeState apvts;

private:
    static juce::AudioProcessorValueTreeState::ParameterLayout createParameterLayout();
    void loadFactoryPresetLocked(int index);

    mutable juce::SpinLock graphLock_;
    cowrack::RackGraph nativeGraph_;
    std::string currentPatchName_ = "Berlin Supersaw FX";
    float patchBpm_ = 132.0f;

    std::atomic<double> sampleRate_{48000.0};
    std::atomic<float> activeBpm_{132.0f};
    std::atomic<int> moduleCount_{0};
    std::atomic<int> cableCount_{0};

    int lastPreset_ = 0;
    float lastMorph_ = -1.0f;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR(CowRackAudioProcessor)
};
