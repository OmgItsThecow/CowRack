cmake_minimum_required(VERSION 3.22)
project(CowRackVST3 VERSION 2.0.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

include(FetchContent)

FetchContent_Declare(
    JUCE
    GIT_REPOSITORY https://github.com/juce-framework/JUCE.git
    GIT_TAG 8.0.4
    GIT_SHALLOW TRUE
)
FetchContent_MakeAvailable(JUCE)

option(COWRACK_USE_NATIVE_CORE "Link standalone C++20 cowrack-core DSP engine instead of JVM bridge" OFF)

if(COWRACK_USE_NATIVE_CORE)
    set(CMAKE_CXX_STANDARD 20)
    set(COWRACK_CORE_BUILD_TESTS OFF CACHE BOOL "" FORCE)
    add_subdirectory(${CMAKE_CURRENT_SOURCE_DIR}/../cowrack-core ${CMAKE_CURRENT_BINARY_DIR}/cowrack-core)
else()
    # Locate JNI headers from JAVA_HOME so we compile cleanly without hard-linking jvm.lib.
    find_package(JNI REQUIRED)
endif()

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

if(COWRACK_USE_NATIVE_CORE)
    target_include_directories(CowRackVST3 PRIVATE Source)
    target_compile_definitions(CowRackVST3 PRIVATE COWRACK_NATIVE_CORE=1)
    target_link_libraries(CowRackVST3 PRIVATE cowrack_core)
else()
    target_sources(CowRackVST3 PRIVATE Source/JvmBridge.cpp)
    target_include_directories(CowRackVST3 PRIVATE
        Source
        ${JNI_INCLUDE_DIRS}
    )
endif()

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
