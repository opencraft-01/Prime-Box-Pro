cmake_minimum_required(VERSION 3.22.1)
project("native-security" CXX)

add_library(native-security SHARED native-security.cpp)

set(CMAKE_CXX_FLAGS_RELEASE "${CMAKE_CXX_FLAGS_RELEASE} -s -O3 -fvisibility=hidden -ffunction-sections -fdata-sections")
set_target_properties(native-security PROPERTIES
    CXX_STANDARD 17
    CXX_STANDARD_REQUIRED ON
)

target_link_libraries(native-security log)
