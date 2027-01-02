#include "PluginEditor.h"

#include <algorithm>

CowRackAudioProcessorEditor::CowRackAudioProcessorEditor(CowRackAudioProcessor& p)
    : AudioProcessorEditor(&p), processor_(p) {
    setSize(560, 290);

    const int numPresets = processor_.getNumPrograms();
    for (int i = 0; i < numPresets; ++i) {
        presetBox_.addItem(processor_.getProgramName(i), i + 1);
    }
    presetBox_.setSelectedId(processor_.getCurrentProgram() + 1, juce::dontSendNotification);
    presetBox_.onChange = [this] {
        const int idx = presetBox_.getSelectedId() - 1;
        if (idx >= 0) processor_.setCurrentProgram(idx);
    };
    addAndMakeVisible(presetBox_);

    loadButton_.setColour(juce::TextButton::buttonColourId, juce::Colour(0xFF232936));
    loadButton_.onClick = [this] { openPatchChooser(); };
    addAndMakeVisible(loadButton_);

    saveButton_.setColour(juce::TextButton::buttonColourId, juce::Colour(0xFF232936));
    saveButton_.onClick = [this] { savePatchChooser(); };
    addAndMakeVisible(saveButton_);

    playButton_.setColour(juce::ToggleButton::tickColourId, juce::Colour(0xFF4FD1C5));
    addAndMakeVisible(playButton_);
    playAttach_ = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment>(
        processor_.apvts, "play", playButton_);

    muteButton_.setColour(juce::ToggleButton::tickColourId, juce::Colour(0xFFFB7185));
    addAndMakeVisible(muteButton_);
    muteAttach_ = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment>(
        processor_.apvts, "mute", muteButton_);

    capAButton_.setColour(juce::TextButton::buttonColourId, juce::Colour(0xFF232936));
    capAButton_.onClick = [this] { processor_.captureSceneSlot(0); };
    addAndMakeVisible(capAButton_);

    capBButton_.setColour(juce::TextButton::buttonColourId, juce::Colour(0xFF232936));
    capBButton_.onClick = [this] { processor_.captureSceneSlot(1); };
    addAndMakeVisible(capBButton_);

    morphSlider_.setSliderStyle(juce::Slider::LinearHorizontal);
    morphSlider_.setTextBoxStyle(juce::Slider::TextBoxRight, false, 48, 20);
    morphSlider_.setColour(juce::Slider::trackColourId, juce::Colour(0xFF4FD1C5));
    morphSlider_.setColour(juce::Slider::thumbColourId, juce::Colour(0xFF81E6D9));
    addAndMakeVisible(morphSlider_);
    morphAttach_ = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(
        processor_.apvts, "morph", morphSlider_);

    morphLabel_.setJustificationType(juce::Justification::centredLeft);
    morphLabel_.setColour(juce::Label::textColourId, juce::Colour(0xFFA1A8B8));
    addAndMakeVisible(morphLabel_);

    gainSlider_.setSliderStyle(juce::Slider::RotaryHorizontalVerticalDrag);
    gainSlider_.setTextBoxStyle(juce::Slider::TextBoxBelow, false, 56, 18);
    gainSlider_.setColour(juce::Slider::rotarySliderFillColourId, juce::Colour(0xFF4FD1C5));
    addAndMakeVisible(gainSlider_);
    gainAttach_ = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(
        processor_.apvts, "gain", gainSlider_);

    gainLabel_.setJustificationType(juce::Justification::centred);
    gainLabel_.setColour(juce::Label::textColourId, juce::Colour(0xFFA1A8B8));
    addAndMakeVisible(gainLabel_);

    statusLabel_.setJustificationType(juce::Justification::centredLeft);
    statusLabel_.setColour(juce::Label::textColourId, juce::Colour(0xFFA1A8B8));
    addAndMakeVisible(statusLabel_);

    startTimerHz(30);
    timerCallback();
}

void CowRackAudioProcessorEditor::openPatchChooser() {
    fileChooser_ = std::make_unique<juce::FileChooser>(
        "Load CowRack Patch (.cowrack / .json)",
        juce::File::getSpecialLocation(juce::File::userHomeDirectory),
        "*.cowrack;*.json"
    );
    const auto chooserFlags = juce::FileBrowserComponent::openMode | juce::FileBrowserComponent::canSelectFiles;
    fileChooser_->launchAsync(chooserFlags, [this](const juce::FileChooser& fc) {
        const auto file = fc.getResult();
        if (!file.existsAsFile()) return;
        std::string err;
        if (!processor_.loadPatchJson(file.loadFileAsString().toStdString(), &err)) {
            statusLabel_.setText("Load error: " + juce::String(err), juce::dontSendNotification);
        }
    });
}

void CowRackAudioProcessorEditor::savePatchChooser() {
    fileChooser_ = std::make_unique<juce::FileChooser>(
        "Save CowRack Patch (.cowrack)",
        juce::File::getSpecialLocation(juce::File::userHomeDirectory).getChildFile(processor_.getPatchName() + ".cowrack"),
        "*.cowrack;*.json"
    );
    const auto chooserFlags = juce::FileBrowserComponent::saveMode | juce::FileBrowserComponent::canSelectFiles;
    fileChooser_->launchAsync(chooserFlags, [this](const juce::FileChooser& fc) {
        const auto file = fc.getResult();
        if (file == juce::File{}) return;
        file.replaceWithText(processor_.exportPatchJson());
    });
}

void CowRackAudioProcessorEditor::timerCallback() {
    const float rawL = std::clamp(processor_.getPeakL() / 5.0f, 0.0f, 1.0f);
    const float rawR = std::clamp(processor_.getPeakR() / 5.0f, 0.0f, 1.0f);
    meterL_ = std::max(rawL, meterL_ * 0.85f);
    meterR_ = std::max(rawR, meterR_ * 0.85f);

    const auto status = juce::String("C++20 Native Core  |  ")
        + processor_.getPatchName()
        + "  (" + juce::String(processor_.getModuleCount()) + " mod / "
        + juce::String(processor_.getCableCount()) + " cables)  |  "
        + juce::String(processor_.getCurrentSampleRate() / 1000.0, 1) + " kHz  |  "
        + juce::String(processor_.getActiveBpm(), 1) + " BPM";
    statusLabel_.setText(status, juce::dontSendNotification);
    repaint(496, 62, 34, 150);
}

void CowRackAudioProcessorEditor::paint(juce::Graphics& g) {
    g.fillAll(juce::Colour(0xFF0C0E12));
    g.setColour(juce::Colour(0xFF1A1E26));
    g.fillRoundedRectangle(12.0f, 12.0f, static_cast<float>(getWidth() - 24), static_cast<float>(getHeight() - 24), 8.0f);
    g.setColour(juce::Colour(0xFF2B3242));
    g.drawRoundedRectangle(12.0f, 12.0f, static_cast<float>(getWidth() - 24), static_cast<float>(getHeight() - 24), 8.0f, 1.0f);

    g.setColour(juce::Colour(0xFF4FD1C5));
    g.setFont(juce::Font(juce::FontOptions(20.0f).withStyle("Bold")));
    g.drawText("COWRACK MODULAR SYNTH", 28, 22, 310, 28, juce::Justification::centredLeft);

    // Native badge
    g.setColour(juce::Colour(0xFF1E3A3A));
    g.fillRoundedRectangle(344.0f, 24.0f, 186.0f, 24.0f, 6.0f);
    g.setColour(juce::Colour(0xFF4FD1C5));
    g.setFont(juce::Font(juce::FontOptions(11.5f).withStyle("Bold")));
    g.drawText("C++20 SIMD  •  72 MODULES", 344, 24, 186, 24, juce::Justification::centred);

    // Stereo VU peak meters (L / R)
    auto drawMeter = [&](int x, float level) {
        const juce::Rectangle<float> bg(static_cast<float>(x), 66.0f, 12.0f, 134.0f);
        g.setColour(juce::Colour(0xFF0E1117));
        g.fillRoundedRectangle(bg, 3.0f);
        const float fillH = bg.getHeight() * level;
        if (fillH > 1.0f) {
            const auto fillRect = bg.withTop(bg.getBottom() - fillH);
            g.setColour(level > 0.88f ? juce::Colour(0xFFFB7185) : juce::Colour(0xFF4FD1C5));
            g.fillRoundedRectangle(fillRect, 3.0f);
        }
        g.setColour(juce::Colour(0xFF2B3242));
        g.drawRoundedRectangle(bg, 3.0f, 1.0f);
    };
    drawMeter(500, meterL_);
    drawMeter(516, meterR_);
}

void CowRackAudioProcessorEditor::resized() {
    presetBox_.setBounds(28, 66, 232, 30);
    loadButton_.setBounds(268, 66, 98, 30);
    saveButton_.setBounds(372, 66, 98, 30);

    playButton_.setBounds(28, 110, 84, 28);
    muteButton_.setBounds(118, 110, 84, 28);
    capAButton_.setBounds(216, 110, 66, 28);
    capBButton_.setBounds(288, 110, 66, 28);

    morphLabel_.setBounds(28, 152, 220, 18);
    morphSlider_.setBounds(28, 172, 326, 28);

    gainSlider_.setBounds(384, 108, 96, 92);
    gainLabel_.setBounds(384, 200, 96, 18);

    statusLabel_.setBounds(28, 238, 504, 22);
}
