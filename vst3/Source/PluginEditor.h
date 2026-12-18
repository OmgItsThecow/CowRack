#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include <juce_gui_basics/juce_gui_basics.h>
#include "PluginProcessor.h"

class CowRackAudioProcessorEditor : public juce::AudioProcessorEditor {
public:
    explicit CowRackAudioProcessorEditor(CowRackAudioProcessor&);
    ~CowRackAudioProcessorEditor() override = default;

    void paint(juce::Graphics&) override;
    void resized() override;

private:
    CowRackAudioProcessor& processor_;

    juce::ComboBox presetBox_;
    juce::ToggleButton playButton_{ "Play" };
    juce::ToggleButton muteButton_{ "Mute" };
    juce::Slider gainSlider_;
    juce::Label gainLabel_{ {}, "GAIN" };
    juce::Label statusLabel_;

    std::unique_ptr<juce::AudioProcessorValueTreeState::ButtonAttachment> playAttach_;
    std::unique_ptr<juce::AudioProcessorValueTreeState::ButtonAttachment> muteAttach_;
    std::unique_ptr<juce::AudioProcessorValueTreeState::SliderAttachment> gainAttach_;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR(CowRackAudioProcessorEditor)
};
