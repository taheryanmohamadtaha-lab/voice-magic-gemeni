cmake_minimum_required(VERSION 3.22.1)
project("voicemagic_dsp" LANGUAGES CXX)

add_library(
    voicemagic_dsp
    SHARED
    dsp_engine.cpp
    jni_bridge.cpp
)

find_library(log-lib log)
find_library(aaudio-lib aaudio)

target_link_libraries(
    voicemagic_dsp
    ${aaudio-lib}
    ${log-lib}
)
