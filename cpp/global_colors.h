// global_colors.h
#ifndef GLOBAL_COLORS_H
#define GLOBAL_COLORS_H

#include <array>

// 全局颜色变量声明
extern std::array<float, 3> g_blueColorHSV;
extern std::array<float, 3> g_pinkColorHSV;

// 颜色更新回调类型
typedef void (*ColorUpdateCallback)(const float* blueColor, const float* pinkColor);

// 函数声明
void setColorUpdateCallback(ColorUpdateCallback callback);
void updateGlobalColors(const float* blueColor, const float* pinkColor);
const float* getBlueColor();
const float* getPinkColor();
void hsvToRgb(float h, float s, float v, float& r, float& g, float& b);

#endif // GLOBAL_COLORS_H