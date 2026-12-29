cmake_minimum_required(VERSION 3.22.1)
project(alpha_runtime LANGUAGES CXX)
add_library(alpha_runtime SHARED runtime_probe.cpp graphics_bridge.cpp)
target_link_libraries(alpha_runtime dl android EGL GLESv2)
