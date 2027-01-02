cmake_minimum_required(VERSION 3.22)
project(CowRackVST3 VERSION 2.0.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

include(FetchContent)

FetchContent_Declare(
    JUCE
    GIT_REPOSITORY https://github.com/juce-framework/JUCE.git
    GIT_TAG 8.0.4
    GIT_SHALLOW TRUE
)
FetchContent_MakeAvailable(JUCE)

set(COWRACK_CORE_BUILD_TESTS OFF CACHE BOOL "" FORCE)
add_subdirectory(${CMAKE_CURRENT_SOURCE_DIR}/../cowrack-core ${CMAKE_CURRENT_BINARY_DIR}/cowrack-core)

juce_add_plugin(CowRackVST3
    COMPANY_NAME "OmgItsThecow"
    BUNDLE_ID "com.cowrack.vst3"
    IS_SYNTH TRUE
    NEEDS_MIDI_INPUT TRUE
    NEEDS_MIDI_OUTPUT FALSE
    IS_MIDI_EFFECT FALSE
    EDITOR_WANTS_KEYBOARD_FOCUS FALSE
    COPY_PLUGIN_AFTER_BUILD FALSE
    PLUGIN_MANUFACTURER_CODE Cwrk
    PLUGIN_CODE Crk1
    FORMATS VST3
    PRODUCT_NAME "CowRack Modular Synth"
)

target_sources(CowRackVST3 PRIVATE
    Source/PluginProcessor.cpp
    Source/PluginEditor.cpp
)

target_include_directories(CowRackVST3 PRIVATE Source)
target_compile_definitions(CowRackVST3 PRIVATE COWRACK_NATIVE_CORE=1)
target_link_libraries(CowRackVST3 PRIVATE cowrack_core)

target_compile_definitions(CowRackVST3 PUBLIC
    JUCE_WEB_BROWSER=0
    JUCE_USE_CURL=0
    JUCE_VST3_CAN_REPLACE_VST2=0
    JUCE_DISPLAY_SPLASH_SCREEN=0
)

target_link_libraries(CowRackVST3 PRIVATE
    juce::juce_audio_utils
    juce::juce_audio_processors
    juce::juce_gui_basics
    PUBLIC
    juce::juce_recommended_config_flags
    juce::juce_recommended_warning_flags
)
