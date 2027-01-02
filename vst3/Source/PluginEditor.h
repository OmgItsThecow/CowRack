#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include <juce_gui_basics/juce_gui_basics.h>
#include "PluginProcessor.h"

class CowRackAudioProcessorEditor : public juce::AudioProcessorEditor,
                                    private juce::Timer {
public:
    explicit CowRackAudioProcessorEditor(CowRackAudioProcessor&);
    ~CowRackAudioProcessorEditor() override = default;

    void paint(juce::Graphics&) override;
    void resized() override;

private:
    void timerCallback() override;
    void openPatchChooser();
    void savePatchChooser();

    CowRackAudioProcessor& processor_;

    juce::ComboBox presetBox_;
    juce::TextButton loadButton_{ "Load .cowrack" };
    juce::TextButton saveButton_{ "Save .cowrack" };
    juce::ToggleButton playButton_{ "Play" };
    juce::ToggleButton muteButton_{ "Mute" };
    juce::TextButton capAButton_{ "Cap A" };
    juce::TextButton capBButton_{ "Cap B" };
    juce::Slider morphSlider_;
    juce::Label morphLabel_{ {}, "SCENE MORPH A <-> B" };
    juce::Slider gainSlider_;
    juce::Label gainLabel_{ {}, "OUTPUT" };
    juce::Label statusLabel_;

    std::unique_ptr<juce::AudioProcessorValueTreeState::ButtonAttachment> playAttach_;
    std::unique_ptr<juce::AudioProcessorValueTreeState::ButtonAttachment> muteAttach_;
    std::unique_ptr<juce::AudioProcessorValueTreeState::SliderAttachment> gainAttach_;
    std::unique_ptr<juce::AudioProcessorValueTreeState::SliderAttachment> morphAttach_;
    std::unique_ptr<juce::FileChooser> fileChooser_;

    float meterL_ = 0.0f;
    float meterR_ = 0.0f;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR(CowRackAudioProcessorEditor)
};
