cmake_minimum_required(VERSION 3.22.1)
project(cactus_jni CXX)

add_library(cactus_jni SHARED cactus_jni.cpp)

target_include_directories(cactus_jni PRIVATE ${CMAKE_CURRENT_SOURCE_DIR})

target_link_libraries(cactus_jni
    ${CMAKE_CURRENT_SOURCE_DIR}/libs/${ANDROID_ABI}/libcactus.a
    log)
