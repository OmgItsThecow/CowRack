cmake_minimum_required(VERSION 3.22.1)
project(cowrack_native LANGUAGES CXX)

find_package(oboe REQUIRED CONFIG)

add_library(cowrack_native SHARED
    OboeAudioBridge.cpp
    SimdDspKernels.cpp
)

target_compile_features(cowrack_native PRIVATE cxx_std_20)

target_link_libraries(cowrack_native
    oboe::oboe
    log
    android
)

target_link_options(cowrack_native PRIVATE "-Wl,-z,max-page-size=16384")
