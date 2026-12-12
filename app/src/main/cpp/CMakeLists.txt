cmake_minimum_required(VERSION 3.22.1)
project("mc2d_native")

add_library(core_rust SHARED IMPORTED)
set_target_properties(core_rust PROPERTIES
    IMPORTED_LOCATION "${CMAKE_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}/libcore_rust.so"
)

add_library(mc2d_bridge SHARED bridge.c)

find_library(log-lib log)

target_link_libraries(mc2d_bridge
    core_rust
    ${log-lib}
)
