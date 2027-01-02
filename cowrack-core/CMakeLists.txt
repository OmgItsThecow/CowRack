cmake_minimum_required(VERSION 3.20)
project(cowrack_core VERSION 2.0.56 LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

add_library(cowrack_core STATIC
    src/DspKernels.cpp
    src/ModuleRegistry.cpp
    src/ExtraModules.cpp
    src/RackGraph.cpp
    src/PatchJson.cpp
    src/CowRackCApi.cpp
)

set_target_properties(cowrack_core PROPERTIES POSITION_INDEPENDENT_CODE ON)

target_include_directories(cowrack_core
    PUBLIC
        ${CMAKE_CURRENT_SOURCE_DIR}/include
)

target_compile_options(cowrack_core PRIVATE
    $<$<CXX_COMPILER_ID:GNU,Clang,AppleClang>:-Wall -Wextra -Wpedantic -O3>
    $<$<CXX_COMPILER_ID:MSVC>:/W4 /O2>
)

option(COWRACK_CORE_BUILD_TESTS "Build cowrack-core headless unit tests" ON)

if(COWRACK_CORE_BUILD_TESTS)
    enable_testing()
    add_executable(cowrack_core_tests tests/core_tests.cpp)
    target_link_libraries(cowrack_core_tests PRIVATE cowrack_core)
    add_test(NAME cowrack_core_tests COMMAND cowrack_core_tests)
endif()
