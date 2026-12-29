cmake_minimum_required(VERSION 3.22.1)
project(sovetchik_whisper LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_C_FLAGS "${CMAKE_C_FLAGS} -O3 -DNDEBUG -march=armv8.2-a+fp16+dotprod")
set(CMAKE_CXX_FLAGS "${CMAKE_CXX_FLAGS} -O3 -DNDEBUG -march=armv8.2-a+fp16+dotprod")

set(GGML_NATIVE            OFF CACHE BOOL   "" FORCE)
set(GGML_CPU_ARM_ARCH      "armv8.2-a+fp16+dotprod" CACHE STRING "" FORCE)
set(GGML_CPU_ALL_VARIANTS  OFF CACHE BOOL   "" FORCE)
set(GGML_OPENMP            OFF CACHE BOOL   "" FORCE)
set(GGML_OPENCL            OFF CACHE BOOL   "" FORCE)
set(GGML_VULKAN            OFF CACHE BOOL   "" FORCE)
set(GGML_BLAS              OFF CACHE BOOL   "" FORCE)

set(WHISPER_BUILD_TESTS    OFF CACHE BOOL   "" FORCE)
set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL   "" FORCE)
set(WHISPER_BUILD_SERVER   OFF CACHE BOOL   "" FORCE)

add_subdirectory(whisper whisper_build)

add_library(sovetchik_whisper SHARED
        whisper_jni.cpp
)


target_include_directories(sovetchik_whisper PRIVATE whisper/include whisper/ggml/include)
target_compile_options(sovetchik_whisper PRIVATE
        -O3 -DNDEBUG -ffunction-sections -fdata-sections)
target_link_options(sovetchik_whisper PRIVATE
        -static-libstdc++ -Wl,--gc-sections)

target_link_libraries(sovetchik_whisper
        whisper
        log)
