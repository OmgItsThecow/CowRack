#include "PluginEditor.h"

CowRackAudioProcessorEditor::CowRackAudioProcessorEditor(CowRackAudioProcessor& p)
    : AudioProcessorEditor(&p), processor_(p) {
    setSize(460, 220);

    auto names = processor_.jvmBridge().presetNames();
    if (names.empty()) {
        for (int i = 0; i < 8; ++i) presetBox_.addItem("Factory Preset " + juce::String(i + 1), i + 1);
    } else {
        for (size_t i = 0; i < names.size(); ++i) presetBox_.addItem(names[i], static_cast<int>(i) + 1);
    }
    presetBox_.setSelectedId(processor_.getCurrentProgram() + 1, juce::dontSendNotification);
    presetBox_.onChange = [this] {
        int idx = presetBox_.getSelectedId() - 1;
        if (idx >= 0) processor_.setCurrentProgram(idx);
    };
    addAndMakeVisible(presetBox_);

    playButton_.setColour(juce::ToggleButton::tickColourId, juce::Colour(0xFF4FD1C5));
    addAndMakeVisible(playButton_);
    playAttach_ = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment>(
        processor_.apvts, "play", playButton_);

    muteButton_.setColour(juce::ToggleButton::tickColourId, juce::Colour(0xFFFB7185));
    addAndMakeVisible(muteButton_);
    muteAttach_ = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment>(
        processor_.apvts, "mute", muteButton_);

    gainSlider_.setSliderStyle(juce::Slider::RotaryHorizontalVerticalDrag);
    gainSlider_.setTextBoxStyle(juce::Slider::TextBoxBelow, false, 56, 18);
    gainSlider_.setColour(juce::Slider::rotarySliderFillColourId, juce::Colour(0xFF4FD1C5));
    addAndMakeVisible(gainSlider_);
    gainAttach_ = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(
        processor_.apvts, "gain", gainSlider_);

    gainLabel_.setJustificationType(juce::Justification::centred);
    gainLabel_.setColour(juce::Label::textColourId, juce::Colour(0xFFA1A8B8));
    addAndMakeVisible(gainLabel_);

    statusLabel_.setText(processor_.jvmBridge().statusText(), juce::dontSendNotification);
    statusLabel_.setJustificationType(juce::Justification::centredLeft);
    statusLabel_.setColour(juce::Label::textColourId, juce::Colour(0xFFA1A8B8));
    addAndMakeVisible(statusLabel_);
}

void CowRackAudioProcessorEditor::paint(juce::Graphics& g) {
    g.fillAll(juce::Colour(0xFF0C0E12));
    g.setColour(juce::Colour(0xFF1A1E26));
    g.fillRoundedRectangle(12.0f, 12.0f, static_cast<float>(getWidth() - 24), static_cast<float>(getHeight() - 24), 8.0f);
    g.setColour(juce::Colour(0xFF2B3242));
    g.drawRoundedRectangle(12.0f, 12.0f, static_cast<float>(getWidth() - 24), static_cast<float>(getHeight() - 24), 8.0f, 1.0f);

    g.setColour(juce::Colour(0xFF4FD1C5));
    g.setFont(juce::Font(juce::FontOptions(20.0f).withStyle("Bold")));
    g.drawText("COWRACK MODULAR SYNTH", 28, 22, 320, 28, juce::Justification::centredLeft);
}

void CowRackAudioProcessorEditor::resized() {
    presetBox_.setBounds(28, 64, 290, 32);
    playButton_.setBounds(28, 114, 110, 32);
    muteButton_.setBounds(148, 114, 110, 32);
    gainSlider_.setBounds(338, 56, 94, 94);
    gainLabel_.setBounds(338, 148, 94, 18);
    statusLabel_.setBounds(28, 174, 404, 22);
}
