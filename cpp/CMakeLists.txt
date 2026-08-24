cmake_minimum_required(VERSION 3.28.0)

# 强制设置 ARM64 工具链
if(NOT DEFINED ANDROID_ABI)
    set(ANDROID_ABI "arm64-v8a")
endif()

# 设置必要的变量
set(ANDROID_STL "c++_shared")
set(ANDROID_TOOLCHAIN "clang")
set(ANDROID_ARM_MODE "arm")
set(ANDROID_ABI "arm64-v8a")
set(CMAKE_ANDROID_NDK ${ANDROID_NDK}) 
set(DOBBY_LIB_DIR ${DOBBY_DIR}/arm64-v8a)
set(CMAKE_CXX_COMPILER_VERSION 17.0.6)
set(CMAKE_C_COMPILER_VERSION 17.0.6)
set(CMAKE_CXX_FLAGS "${CMAKE_CXX_FLAGS} -std=c++17 -Wall -Wextra")

# 项目名称
project("libajarAI")


# 首先查找日志库
find_library(log-lib log)

include_directories(
    ${ANDROID_NDK}/toolchains/llvm/prebuilt/linux-arm/sysroot/usr/include/c++/v1/
    ${ANDROID_NDK}/sysroot/usr/include
)


add_compile_options(-mllvm -disable-llvm-optzns)

# 添加源文件 - 确保这个路径是正确的！
add_library(
    libajarAI
    SHARED
    hitbox.cpp
  TextColor.cpp
    velocity.cpp
    native_renderer.cpp
    signaturech1ck.cpp
    playerpos.cpp
    swing.cpp
    targetstrafe.cpp
    FOV.h
    stb_truetype.h
    CrosshairRad.h
  hook.cpp
  And64InlineHook.cpp
  global_time.cpp
  global_time.h
  global_colors.cpp
  global_colors.h
  PointChainer.cpp
  PointChainer.h
 BlockCount.cpp
 ModelMatrix.cpp
)




# 链接库 - 现在 log-lib 已经定义了
target_link_libraries(libajarAI
                      android
                      GLESv3
                      EGL
                      jnigraphics
                      ${log-lib}
                      -pthread
                      -lc++_shared)

# 设置 C++ 标准
set_target_properties(libajarAI PROPERTIES
    CXX_STANDARD 17
    CXX_STANDARD_REQUIRED ON
)