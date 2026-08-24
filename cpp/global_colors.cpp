// global_colors.cpp
#include "global_colors.h"
#include <array>
#include <cstring>
#include <cmath>
#include <jni.h>

// 初始化全局颜色变量（柔和蓝色和粉色）
std::array<float, 3> g_blueColorHSV = {210.0f, 0.4f, 1.0f};    // 柔和蓝色
std::array<float, 3> g_pinkColorHSV = {330.0f, 0.3f, 1.0f};    // 柔和粉色

static ColorUpdateCallback g_colorUpdateCallback = nullptr;

void setColorUpdateCallback(ColorUpdateCallback callback) {
    g_colorUpdateCallback = callback;
}

void updateGlobalColors(const float* blueColor, const float* pinkColor) {
    // 更新蓝色
    if (blueColor) {
        g_blueColorHSV[0] = blueColor[0];
        g_blueColorHSV[1] = blueColor[1];
        g_blueColorHSV[2] = blueColor[2];
    }
    
    // 更新粉色
    if (pinkColor) {
        g_pinkColorHSV[0] = pinkColor[0];
        g_pinkColorHSV[1] = pinkColor[1];
        g_pinkColorHSV[2] = pinkColor[2];
    }
    
    // 通知回调
    if (g_colorUpdateCallback) {
        g_colorUpdateCallback(g_blueColorHSV.data(), g_pinkColorHSV.data());
    }
}

const float* getBlueColor() {
    return g_blueColorHSV.data();
}

const float* getPinkColor() {
    return g_pinkColorHSV.data();
}

void hsvToRgb(float h, float s, float v, float& r, float& g, float& b) {
    if (s <= 0.0f) {
        r = g = b = v;
        return;
    }
    
    h = fmod(h, 360.0f);
    if (h < 0) h += 360.0f;
    
    h /= 60.0f;
    int i = (int)h;
    float f = h - i;
    float p = v * (1 - s);
    float q = v * (1 - s * f);
    float t = v * (1 - s * (1 - f));
    
    switch (i) {
        case 0: r = v; g = t; b = p; break;
        case 1: r = q; g = v; b = p; break;
        case 2: r = p; g = v; b = t; break;
        case 3: r = p; g = q; b = v; break;
        case 4: r = t; g = p; b = v; break;
        case 5: r = v; g = p; b = q; break;
    }
}

// JNI函数实现
extern "C" {

JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_HudEditor_nativeUpdateGlobalColors(
    JNIEnv *env, 
    jobject thiz,
    jfloatArray blue_hsv,
    jfloatArray pink_hsv) {
    
    if (blue_hsv != nullptr && env->GetArrayLength(blue_hsv) == 3) {
        jfloat* blue_elements = env->GetFloatArrayElements(blue_hsv, nullptr);
        updateGlobalColors(blue_elements, nullptr);
        env->ReleaseFloatArrayElements(blue_hsv, blue_elements, 0);
    }
    
    if (pink_hsv != nullptr && env->GetArrayLength(pink_hsv) == 3) {
        jfloat* pink_elements = env->GetFloatArrayElements(pink_hsv, nullptr);
        updateGlobalColors(nullptr, pink_elements);
        env->ReleaseFloatArrayElements(pink_hsv, pink_elements, 0);
    }
}

JNIEXPORT jfloatArray JNICALL
Java_com_example_xposedfloatingwindow_HudEditor_nativeGetBlueColor(
    JNIEnv *env, 
    jobject thiz) {
    
    const float* blue_color = getBlueColor();
    jfloatArray result = env->NewFloatArray(3);
    env->SetFloatArrayRegion(result, 0, 3, blue_color);
    return result;
}

JNIEXPORT jfloatArray JNICALL
Java_com_example_xposedfloatingwindow_HudEditor_nativeGetPinkColor(
    JNIEnv *env, 
    jobject thiz) {
    
    const float* pink_color = getPinkColor();
    jfloatArray result = env->NewFloatArray(3);
    env->SetFloatArrayRegion(result, 0, 3, pink_color);
    return result;
}

}