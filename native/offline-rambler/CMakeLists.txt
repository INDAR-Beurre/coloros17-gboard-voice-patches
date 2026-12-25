cmake_minimum_required(VERSION 3.22)
project(coloros17_offline_rambler LANGUAGES C CXX)

# Source tree of github.com/tetherto/qvac-fabric-speech.cpp, prepared by build.sh.
set(SPEECH_CPP_DIR "" CACHE PATH "qvac-fabric-speech.cpp checkout")

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(PARAKEET_BUILD_EXECUTABLES OFF CACHE BOOL "" FORCE)
set(PARAKEET_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(PARAKEET_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(PARAKEET_INSTALL OFF CACHE BOOL "" FORCE)
set(PARAKEET_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_CPU_ALL_VARIANTS OFF CACHE BOOL "" FORCE)
set(GGML_BACKEND_DL OFF CACHE BOOL "" FORCE)
set(GGML_VULKAN OFF CACHE BOOL "" FORCE)
set(GGML_OPENCL OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE ON CACHE BOOL "" FORCE)

add_compile_options(-ffunction-sections -fdata-sections)
add_subdirectory(${SPEECH_CPP_DIR}/engines/parakeet parakeet EXCLUDE_FROM_ALL)

set(LIBRARY_NAME coloros17_offline CACHE STRING "Output library name")
add_library(offline SHARED offline_rambler.cpp)
set_target_properties(offline PROPERTIES OUTPUT_NAME ${LIBRARY_NAME}
    CXX_VISIBILITY_PRESET hidden)
target_link_libraries(offline PRIVATE qvac::parakeet log)
target_link_options(offline PRIVATE -Wl,--gc-sections -Wl,--exclude-libs,ALL -s)
