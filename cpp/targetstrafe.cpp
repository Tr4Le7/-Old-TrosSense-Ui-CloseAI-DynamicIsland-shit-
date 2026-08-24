#include <unistd.h>
#include <fcntl.h>
#include <dirent.h>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <string>
#include <fstream>
#include <vector>
#include <cstdint>
#include <cmath>
#include <android/log.h>
#include <jni.h>
#include <pthread.h>
#include <link.h>
#include <dlfcn.h>
#include <sys/mman.h>

#define LOG_TAG "CircleMod"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)

// 错误码定义
#define CIRCLE_ERROR_NONE 0
#define CIRCLE_ERROR_BASE_ADDR -1
#define CIRCLE_ERROR_POINTER_CHAIN -2
#define CIRCLE_ERROR_MEMORY_ACCESS -3
#define CIRCLE_ERROR_INVALID_PLAYER -4
#define CIRCLE_ERROR_THREAD -5
#define CIRCLE_ERROR_MAPS_FILE -6

bool circle_shouldStop = false;

// 动态碰撞箱目标值，通过JNI设置
static float circle_dynamicHitboxTarget = 5.2f; // 默认值
constexpr float HITBOX_DEFAULT_VALUE = 0.6f;

// ARM64标签清除掩码
constexpr uint64_t CIRCLE_ARM64_TAG_MASK = 0x0000FFFFFFFFFFFFULL;

// 清除ARM64标签
inline uint64_t circle_clean_pointer(uint64_t addr) {
    if (addr == 0) {
        LOGW("尝试清理空指针");
        return 0;
    }
    return addr & CIRCLE_ARM64_TAG_MASK;
}

// 获取bss段基址
uint64_t circle_getbss(int* errorCode = nullptr) {
    LOGD("开始获取bss段基址");
    
    FILE* fp = fopen("/proc/self/maps", "r");
    if (!fp) {
        LOGE("打开maps文件失败: %s", strerror(errno));
        if (errorCode) *errorCode = CIRCLE_ERROR_MAPS_FILE;
        return 0;
    }
    
    char line[1024];
    uint64_t bss_addr = 0;
    bool found_lib = false;
    int line_count = 0;
    
    while (fgets(line, sizeof(line), fp)) {
        line_count++;
        
        // 查找libminecraftpe.so
        if (strstr(line, "libminecraftpe.so") && strstr(line, "r--p")) {
            LOGD("在第%d行找到libminecraftpe.so: %s", line_count, line);
            found_lib = true;
        }
        
        // 找到.bss段
        if (found_lib && strstr(line, "[anon:.bss]")) {
            LOGD("在第%d行找到.bss段: %s", line_count, line);
            if (sscanf(line, "%lx", &bss_addr) == 1) {
                LOGI("成功获取bss段基址: 0x%lx", bss_addr);
            } else {
                LOGE("解析bss地址失败: %s", line);
            }
            break;
        }
    }
    
    fclose(fp);
    
    if (bss_addr == 0) {
        LOGE("未找到bss段基址，已扫描%d行", line_count);
        if (errorCode) *errorCode = CIRCLE_ERROR_BASE_ADDR;
    }
    
    return bss_addr;
}

// 直接内存读取/写入函数
inline uint64_t circle_lsp64(uint64_t addr, const char* context = "") {
    if (addr == 0) {
        LOGW("尝试读取空指针地址 [%s]", context);
        return 0;
    }
    
    try {
        uint64_t value = *reinterpret_cast<uint64_t*>(addr);
        uint64_t cleaned_value = circle_clean_pointer(value);
        LOGD("读取地址 0x%lx -> 0x%lx [%s]", addr, cleaned_value, context);
        return cleaned_value;
    } catch (...) {
        LOGE("读取地址 0x%lx 时发生异常 [%s]", addr, context);
        return 0;
    }
}

inline int circle_WriteAddress_FLOAT(uint64_t addr, float value, const char* context = "") {
    if (addr == 0) {
        LOGE("尝试写入空指针地址 [%s]", context);
        return -1;
    }
    
    try {
        *reinterpret_cast<float*>(addr) = value;
        LOGD("写入地址 0x%lx = %.3f [%s]", addr, value, context);
        return 0;
    } catch (...) {
        LOGE("写入地址 0x%lx 时发生异常 [%s]", addr, context);
        return -1;
    }
}

inline float circle_ReadAddress_FLOAT(uint64_t addr, const char* context = "") {
    if (addr == 0) {
        LOGW("尝试从空指针读取浮点数 [%s]", context);
        return 0.0f;
    }
    
    try {
        float value = *reinterpret_cast<float*>(addr);
        LOGD("读取浮点数 0x%lx = %.3f [%s]", addr, value, context);
        return value;
    } catch (...) {
        LOGE("读取浮点数 0x%lx 时发生异常 [%s]", addr, context);
        return 0.0f;
    }
}

// 获取玩家自己的X碰撞箱地址（索引0）
uint64_t circle_getSelfXHitboxAddress(uint64_t base) {
    LOGD("开始获取自身X碰撞箱地址，基址: 0x%lx", base);
    
    if (base == 0) {
        LOGE("基址为空");
        return 0;
    }
    
    uint64_t currentAddr = base + 0x86A20;
    LOGD("步骤1: 基址 + 0x86A20 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤1");
    if (!currentAddr) {
        LOGE("步骤1失败: 指针链中断");
        return 0;
    }
    
    currentAddr = currentAddr + 0x1D0;
    LOGD("步骤2: 地址 + 0x1D0 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤2");
    if (!currentAddr) {
        LOGE("步骤2失败: 指针链中断");
        return 0;
    }
    
    currentAddr = currentAddr + 0x248;
    LOGD("步骤3: 地址 + 0x248 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤3");
    if (!currentAddr) {
        LOGE("步骤3失败: 指针链中断");
        return 0;
    }
    
    currentAddr = circle_lsp64(currentAddr, "步骤4");
    if (!currentAddr) {
        LOGE("步骤4失败: 指针链中断");
        return 0;
    }
    
    currentAddr = currentAddr + 0x2E8;
    LOGD("步骤5: 地址 + 0x2E8 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤5");
    if (!currentAddr) {
        LOGE("步骤5失败: 指针链中断");
        return 0;
    }
    
    uint64_t finalAddr = currentAddr + 0x18;
    LOGI("成功获取自身X碰撞箱地址: 0x%lx", finalAddr);
    
    return finalAddr;
}

// 获取指定玩家索引的X碰撞箱地址
uint64_t circle_getPlayerXHitboxAddress(uint64_t base, int playerIndex) {
    LOGD("开始获取玩家%d的X碰撞箱地址，基址: 0x%lx", playerIndex, base);
    
    if (base == 0) {
        LOGE("基址为空");
        return 0;
    }
    
    if (playerIndex < 0 || playerIndex > 50) {
        LOGE("玩家索引无效: %d", playerIndex);
        return 0;
    }
    
    uint64_t currentAddr = base + 0x86A20;
    LOGD("步骤1: 基址 + 0x86A20 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤1");
    if (!currentAddr) {
        LOGE("步骤1失败: 指针链中断");
        return 0;
    }
    
    currentAddr = currentAddr + 0x1D0;
    LOGD("步骤2: 地址 + 0x1D0 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤2");
    if (!currentAddr) {
        LOGE("步骤2失败: 指针链中断");
        return 0;
    }
    
    currentAddr = currentAddr + 0x248;
    LOGD("步骤3: 地址 + 0x248 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤3");
    if (!currentAddr) {
        LOGE("步骤3失败: 指针链中断");
        return 0;
    }
    
    currentAddr = currentAddr + (0x10 * playerIndex);
    LOGD("步骤4: 地址 + 0x%x = 0x%lx", 0x10 * playerIndex, currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤4");
    if (!currentAddr) {
        LOGW("玩家%d不存在或指针链中断", playerIndex);
        return 0;
    }
    
    currentAddr = currentAddr + 0x2E8;
    LOGD("步骤5: 地址 + 0x2E8 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤5");
    if (!currentAddr) {
        LOGE("步骤5失败: 指针链中断");
        return 0;
    }
    
    uint64_t finalAddr = currentAddr + 0x18;
    LOGI("成功获取玩家%d的X碰撞箱地址: 0x%lx", playerIndex, finalAddr);
    
    return finalAddr;
}

// 获取玩家Y坐标地址
uint64_t circle_getPlayerYAddress(uint64_t xHitboxAddr) {
    if (xHitboxAddr == 0) {
        LOGE("X碰撞箱地址为空，无法获取Y坐标地址");
        return 0;
    }
    return xHitboxAddr - 0x14;
}

// 获取玩家X坐标地址
uint64_t circle_getPlayerXAddress(uint64_t xHitboxAddr) {
    if (xHitboxAddr == 0) {
        LOGE("X碰撞箱地址为空，无法获取X坐标地址");
        return 0;
    }
    return xHitboxAddr - 0x18;
}

// 获取玩家Z坐标地址
uint64_t circle_getPlayerZAddress(uint64_t xHitboxAddr) {
    if (xHitboxAddr == 0) {
        LOGE("X碰撞箱地址为空，无法获取Z坐标地址");
        return 0;
    }
    return xHitboxAddr - 0x10;
}

// 获取玩家X motion地址
uint64_t circle_getPlayerXMotionAddress(uint64_t base) {
    LOGD("开始获取玩家X motion地址，基址: 0x%lx", base);
    
    if (base == 0) {
        LOGE("基址为空");
        return 0;
    }
    
    uint64_t currentAddr = base + 0x86A20;
    LOGD("步骤1: 基址 + 0x86A20 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤1");
    if (!currentAddr) {
        LOGE("步骤1失败: 指针链中断");
        return 0;
    }
    
    currentAddr = currentAddr + 0x1D0;
    LOGD("步骤2: 地址 + 0x1D0 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤2");
    if (!currentAddr) {
        LOGE("步骤2失败: 指针链中断");
        return 0;
    }
    
    currentAddr = currentAddr + 0x248;
    LOGD("步骤3: 地址 + 0x248 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤3");
    if (!currentAddr) {
        LOGE("步骤3失败: 指针链中断");
        return 0;
    }
    
    currentAddr = circle_lsp64(currentAddr, "步骤4");
    if (!currentAddr) {
        LOGE("步骤4失败: 指针链中断");
        return 0;
    }
    
    currentAddr = currentAddr + 0x2E0;
    LOGD("步骤5: 地址 + 0x2E0 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤5");
    if (!currentAddr) {
        LOGE("步骤5失败: 指针链中断");
        return 0;
    }
    
    uint64_t finalAddr = currentAddr + 0x18;
    LOGI("成功获取玩家X motion地址: 0x%lx", finalAddr);
    
    return finalAddr;
}

// 获取玩家Y motion地址
uint64_t circle_getPlayerYMotionAddress(uint64_t base) {
    LOGD("开始获取玩家Y motion地址，基址: 0x%lx", base);
    
    if (base == 0) {
        LOGE("基址为空");
        return 0;
    }
    
    uint64_t currentAddr = base + 0x86A20;
    LOGD("步骤1: 基址 + 0x86A20 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤1");
    if (!currentAddr) {
        LOGE("步骤1失败: 指针链中断");
        return 0;
    }
    
    currentAddr = currentAddr + 0x1D0;
    LOGD("步骤2: 地址 + 0x1D0 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤2");
    if (!currentAddr) {
        LOGE("步骤2失败: 指针链中断");
        return 0;
    }
    
    currentAddr = currentAddr + 0x248;
    LOGD("步骤3: 地址 + 0x248 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤3");
    if (!currentAddr) {
        LOGE("步骤3失败: 指针链中断");
        return 0;
    }
    
    currentAddr = circle_lsp64(currentAddr, "步骤4");
    if (!currentAddr) {
        LOGE("步骤4失败: 指针链中断");
        return 0;
    }
    
    currentAddr = currentAddr + 0x2E0;
    LOGD("步骤5: 地址 + 0x2E0 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤5");
    if (!currentAddr) {
        LOGE("步骤5失败: 指针链中断");
        return 0;
    }
    
    uint64_t finalAddr = currentAddr + 0x1C;
    LOGI("成功获取玩家Y motion地址: 0x%lx", finalAddr);
    
    return finalAddr;
}

// 获取玩家Z motion地址
uint64_t circle_getPlayerZMotionAddress(uint64_t base) {
    LOGD("开始获取玩家Z motion地址，基址: 0x%lx", base);
    
    if (base == 0) {
        LOGE("基址为空");
        return 0;
    }
    
    uint64_t currentAddr = base + 0x86A20;
    LOGD("步骤1: 基址 + 0x86A20 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤1");
    if (!currentAddr) {
        LOGE("步骤1失败: 指针链中断");
        return 0;
    }
    
    currentAddr = currentAddr + 0x1D0;
    LOGD("步骤2: 地址 + 0x1D0 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤2");
    if (!currentAddr) {
        LOGE("步骤2失败: 指针链中断");
        return 0;
    }
    
    currentAddr = currentAddr + 0x248;
    LOGD("步骤3: 地址 + 0x248 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤3");
    if (!currentAddr) {
        LOGE("步骤3失败: 指针链中断");
        return 0;
    }
    
    currentAddr = circle_lsp64(currentAddr, "步骤4");
    if (!currentAddr) {
        LOGE("步骤4失败: 指针链中断");
        return 0;
    }
    
    currentAddr = currentAddr + 0x2E0;
    LOGD("步骤5: 地址 + 0x2E0 = 0x%lx", currentAddr);
    
    currentAddr = circle_lsp64(currentAddr, "步骤5");
    if (!currentAddr) {
        LOGE("步骤5失败: 指针链中断");
        return 0;
    }
    
    uint64_t finalAddr = currentAddr + 0x20;
    LOGI("成功获取玩家Z motion地址: 0x%lx", finalAddr);
    
    return finalAddr;
}

// 计算两个坐标点之间的距离
inline float circle_calculateDistance(float x1, float y1, float z1, float x2, float y2, float z2) {
    float dx = x1 - x2;
    float dy = y1 - y2;
    float dz = z1 - z2;
    return std::sqrt(dx * dx + dy * dy + dz * dz);
}

// 平滑插值函数
inline float circle_lerp(float a, float b, float t) {
    return a + (b - a) * t;
}

// 指数平滑插值函数
inline float circle_lerpExp(float a, float b, float t, float deltaTime) {
    // 指数平滑：使用指数衰减
    float factor = 1.0f - std::exp(-t * deltaTime * 10.0f);
    return a + (b - a) * factor;
}

// 检查玩家碰撞箱值是否符合条件
inline bool circle_isValidHitboxTarget(float hitboxValue) {
    bool isDefault = (std::abs(hitboxValue - HITBOX_DEFAULT_VALUE) < 0.001f);
    bool isDynamic = (std::abs(hitboxValue - circle_dynamicHitboxTarget) < 0.001f);
    
    if (isDefault || isDynamic) {
        LOGD("碰撞箱值 %.3f 有效 (默认: %d, 动态: %d)", 
              hitboxValue, isDefault, isDynamic);
        return true;
    }
    
    LOGD("碰撞箱值 %.3f 无效，期望: %.3f 或 %.3f", 
          hitboxValue, HITBOX_DEFAULT_VALUE, circle_dynamicHitboxTarget);
    return false;
}

// 绕玩家转圈功能（优化版）
int circle_aroundPlayerOptimized() {
    LOGD("开始智能绕圈检查");
    
    int errorCode = CIRCLE_ERROR_NONE;
    uint64_t circle_base = circle_getbss(&errorCode);
    
    if (circle_base == 0) {
        LOGE("获取基址失败，错误码: %d", errorCode);
        return errorCode;
    }
    
    LOGI("成功获取基址: 0x%lx", circle_base);

    const float CIRCLE_TRIGGER_DISTANCE = 4.0f;    // 触发距离：4格
    const float CIRCLE_RADIUS = 2.0f;              // 转圈半径
    const float CIRCLE_MOVE_SPEED = 0.4f;          // 移动速度（降低速度使运动更平滑）
    const float ANGLE_INCREMENT = 0.03f;           // 角度增量（减小使转动更平滑）
    const float SMOOTH_FACTOR = 0.15f;             // 平滑因子
    const float POSITION_SMOOTH_FACTOR = 0.1f;     // 位置平滑因子
    const float MIN_DISTANCE_TO_CENTER = 0.5f;     // 最小到中心距离
    
    static float circle_targetAngle = 0.0f;        // 目标角度
    static float circle_currentAngle = 0.0f;       // 当前角度
    static float circle_lastX = 0.0f;              // 上次X motion
    static float circle_lastZ = 0.0f;              // 上次Z motion
    static float circle_lastY = 0.0f;              // 上次Y motion
    static bool circle_clockwise = true;           // 绕圈方向
    static float circle_lastTargetX = 0.0f;        // 上次目标X位置
    static float circle_lastTargetZ = 0.0f;        // 上次目标Z位置
    
    // 读取自己的位置和motion地址
    uint64_t circle_selfXHitboxAddr = circle_getSelfXHitboxAddress(circle_base);
    if (circle_selfXHitboxAddr == 0) {
        LOGE("获取自身碰撞箱地址失败");
        return CIRCLE_ERROR_POINTER_CHAIN;
    }
    
    uint64_t circle_selfXAddr = circle_getPlayerXAddress(circle_selfXHitboxAddr);
    uint64_t circle_selfYAddr = circle_getPlayerYAddress(circle_selfXHitboxAddr);
    uint64_t circle_selfZAddr = circle_getPlayerZAddress(circle_selfXHitboxAddr);
    
    if (circle_selfXAddr == 0 || circle_selfYAddr == 0 || circle_selfZAddr == 0) {
        LOGE("获取自身坐标地址失败");
        return CIRCLE_ERROR_POINTER_CHAIN;
    }
    
    // 获取自身motion地址
    uint64_t circle_selfXMotionAddr = circle_getPlayerXMotionAddress(circle_base);
    uint64_t circle_selfYMotionAddr = circle_getPlayerYMotionAddress(circle_base);
    uint64_t circle_selfZMotionAddr = circle_getPlayerZMotionAddress(circle_base);
    
    if (circle_selfXMotionAddr == 0 || circle_selfYMotionAddr == 0 || circle_selfZMotionAddr == 0) {
        LOGE("获取自身motion地址失败");
        return CIRCLE_ERROR_POINTER_CHAIN;
    }
    
    float circle_selfX = circle_ReadAddress_FLOAT(circle_selfXAddr, "自身X坐标");
    float circle_selfY = circle_ReadAddress_FLOAT(circle_selfYAddr, "自身Y坐标");
    float circle_selfZ = circle_ReadAddress_FLOAT(circle_selfZAddr, "自身Z坐标");
    
    LOGD("自身位置: (%.3f, %.3f, %.3f)", circle_selfX, circle_selfY, circle_selfZ);
    
    // 寻找最近的符合条件的玩家
    int circle_nearestPlayerIndex = -1;
    float circle_minDistance = CIRCLE_TRIGGER_DISTANCE;
    float circle_targetX = 0.0f, circle_targetY = 0.0f, circle_targetZ = 0.0f;
    float circle_targetHitboxValue = 0.0f;
    
    LOGD("开始扫描其他玩家...");
    
    // 扫描其他玩家（从1开始，排除自己）
    for (int circle_i = 1; circle_i <= 50; circle_i++) {
        uint64_t circle_playerXHitboxAddr = circle_getPlayerXHitboxAddress(circle_base, circle_i);
        if (circle_playerXHitboxAddr == 0) {
            LOGD("玩家%d不存在或指针链中断，跳过", circle_i);
            continue;
        }
        
        // 读取其他玩家位置和碰撞箱值
        uint64_t circle_playerXAddr = circle_getPlayerXAddress(circle_playerXHitboxAddr);
        uint64_t circle_playerYAddr = circle_getPlayerYAddress(circle_playerXHitboxAddr);
        uint64_t circle_playerZAddr = circle_getPlayerZAddress(circle_playerXHitboxAddr);
        
        if (circle_playerXAddr == 0 || circle_playerYAddr == 0 || circle_playerZAddr == 0) {
            LOGW("玩家%d坐标地址无效，跳过", circle_i);
            continue;
        }
        
        float circle_playerX = circle_ReadAddress_FLOAT(circle_playerXAddr, "玩家X坐标");
        float circle_playerY = circle_ReadAddress_FLOAT(circle_playerYAddr, "玩家Y坐标");
        float circle_playerZ = circle_ReadAddress_FLOAT(circle_playerZAddr, "玩家Z坐标");
        
        // 读取玩家的X碰撞箱值
        float circle_playerHitboxValue = circle_ReadAddress_FLOAT(circle_playerXHitboxAddr, "玩家碰撞箱值");
        
        // 计算距离
        float circle_distance = circle_calculateDistance(circle_selfX, circle_selfY, circle_selfZ, 
                                                       circle_playerX, circle_playerY, circle_playerZ);
        
        LOGD("玩家%d: 位置(%.3f, %.3f, %.3f), 距离%.3f, 碰撞箱%.3f", 
              circle_i, circle_playerX, circle_playerY, circle_playerZ, 
              circle_distance, circle_playerHitboxValue);
        
        // 如果距离小于触发距离、距离比当前最近玩家更近、且碰撞箱值符合条件
        if (circle_distance < circle_minDistance && 
            circle_distance > MIN_DISTANCE_TO_CENTER && 
            circle_isValidHitboxTarget(circle_playerHitboxValue)) {
            
            circle_minDistance = circle_distance;
            circle_nearestPlayerIndex = circle_i;
            circle_targetX = circle_playerX;
            circle_targetY = circle_playerY;
            circle_targetZ = circle_playerZ;
            circle_targetHitboxValue = circle_playerHitboxValue;
            
            LOGD("更新最近玩家: 玩家%d, 距离%.3f", circle_i, circle_distance);
        }
    }
    
    // 如果4格内没有符合条件的玩家，停止运动
    if (circle_nearestPlayerIndex == -1) {
        LOGI("4格内没有符合条件的玩家，停止运动");
        
        try {
            // 平滑停止
            float circle_stopX = circle_lerp(circle_lastX, 0.0f, SMOOTH_FACTOR);
            float circle_stopZ = circle_lerp(circle_lastZ, 0.0f, SMOOTH_FACTOR);
            float circle_stopY = circle_lerp(circle_lastY, 0.0f, SMOOTH_FACTOR);
            
            if (std::abs(circle_stopX) > 0.01f || std::abs(circle_stopZ) > 0.01f || std::abs(circle_stopY) > 0.01f) {
                circle_WriteAddress_FLOAT(circle_selfXMotionAddr, circle_stopX, "停止X motion");
                circle_WriteAddress_FLOAT(circle_selfYMotionAddr, circle_stopY, "停止Y motion");
                circle_WriteAddress_FLOAT(circle_selfZMotionAddr, circle_stopZ, "停止Z motion");
                circle_lastX = circle_stopX;
                circle_lastY = circle_stopY;
                circle_lastZ = circle_stopZ;
            } else {
                // 完全停止
                circle_WriteAddress_FLOAT(circle_selfXMotionAddr, 0.0f, "停止X motion");
                circle_WriteAddress_FLOAT(circle_selfYMotionAddr, 0.0f, "停止Y motion");
                circle_WriteAddress_FLOAT(circle_selfZMotionAddr, 0.0f, "停止Z motion");
                circle_lastX = 0.0f;
                circle_lastY = 0.0f;
                circle_lastZ = 0.0f;
            }
            
            // 重置角度
            circle_targetAngle = 0.0f;
            circle_currentAngle = 0.0f;
            
        } catch (...) {
            LOGE("停止运动时发生异常");
            return CIRCLE_ERROR_MEMORY_ACCESS;
        }
        
        return CIRCLE_ERROR_NONE;
    }
    
    // 找到符合条件的玩家，开始智能绕圈
    LOGI("发现最近目标玩家%d，距离%.2f，碰撞箱值%.1f，开始智能绕圈", 
         circle_nearestPlayerIndex, circle_minDistance, circle_targetHitboxValue);
    
    try {
        // 平滑目标位置，避免突然变化
        circle_lastTargetX = circle_lerp(circle_lastTargetX, circle_targetX, POSITION_SMOOTH_FACTOR);
        circle_lastTargetZ = circle_lerp(circle_lastTargetZ, circle_targetZ, POSITION_SMOOTH_FACTOR);
        
        LOGD("平滑后目标位置: (%.3f, %.3f)", circle_lastTargetX, circle_lastTargetZ);
        
        // 计算当前相对于目标的方位角度
        float circle_dx = circle_selfX - circle_lastTargetX;
        float circle_dz = circle_selfZ - circle_lastTargetZ;
        float circle_currentPosAngle = std::atan2(circle_dz, circle_dx);
        
        // 更新目标角度（平滑增加）
        circle_targetAngle += (circle_clockwise ? ANGLE_INCREMENT : -ANGLE_INCREMENT);
        
        // 平滑过渡到目标角度
        circle_currentAngle = circle_lerp(circle_currentAngle, circle_targetAngle, SMOOTH_FACTOR);
        
        LOGD("当前位置角度: %.3f, 目标角度: %.3f, 当前角度: %.3f, 方向: %s", 
              circle_currentPosAngle, circle_targetAngle, circle_currentAngle, 
              circle_clockwise ? "顺时针" : "逆时针");
        
        // 计算圆周上的目标位置
        float circle_desiredX = circle_lastTargetX + CIRCLE_RADIUS * std::cos(circle_currentAngle);
        float circle_desiredZ = circle_lastTargetZ + CIRCLE_RADIUS * std::sin(circle_currentAngle);
        
        LOGD("圆周目标位置: (%.3f, %.3f)", circle_desiredX, circle_desiredZ);
        
        // 计算从当前位置到目标位置的方向向量
        float circle_dirX = circle_desiredX - circle_selfX;
        float circle_dirZ = circle_desiredZ - circle_selfZ;
        
        // 归一化方向向量并乘以速度
        float circle_length = std::sqrt(circle_dirX * circle_dirX + circle_dirZ * circle_dirZ);
        LOGD("方向向量长度: %.3f", circle_length);
        
        if (circle_length > 0.1f) {
            circle_dirX = (circle_dirX / circle_length) * CIRCLE_MOVE_SPEED;
            circle_dirZ = (circle_dirZ / circle_length) * CIRCLE_MOVE_SPEED;
            
            LOGD("归一化后方向向量: (%.3f, %.3f)", circle_dirX, circle_dirZ);
            
            // 平滑过渡：使用插值让运动更平滑
            float circle_smoothX = circle_lerp(circle_lastX, circle_dirX, SMOOTH_FACTOR);
            float circle_smoothZ = circle_lerp(circle_lastZ, circle_dirZ, SMOOTH_FACTOR);
            float circle_smoothY = 0.0f; // Y方向不移动
            
            LOGD("平滑后运动向量: X=%.3f, Z=%.3f", circle_smoothX, circle_smoothZ);
            
            // 写入平滑后的motion向量
            int writeResult = 0;
            writeResult |= circle_WriteAddress_FLOAT(circle_selfXMotionAddr, circle_smoothX, "X motion");
            writeResult |= circle_WriteAddress_FLOAT(circle_selfYMotionAddr, circle_smoothY, "Y motion");
            writeResult |= circle_WriteAddress_FLOAT(circle_selfZMotionAddr, circle_smoothZ, "Z motion");
            
            if (writeResult == 0) {
                LOGI("设置智能运动向量: X=%.3f, Z=%.3f, 角度=%.2f, 方向=%s, 距离中心=%.2f", 
                     circle_smoothX, circle_smoothZ, circle_currentAngle, 
                     circle_clockwise ? "顺时针" : "逆时针", circle_minDistance);
                circle_lastX = circle_smoothX;
                circle_lastZ = circle_smoothZ;
                circle_lastY = circle_smoothY;
            } else {
                LOGE("写入运动向量失败，错误码: %d", writeResult);
                return CIRCLE_ERROR_MEMORY_ACCESS;
            }
        } else {
            LOGD("方向向量长度过小，跳过本次移动");
        }
    } catch (const std::exception& e) {
        LOGE("智能绕圈时发生异常: %s", e.what());
        return CIRCLE_ERROR_MEMORY_ACCESS;
    } catch (...) {
        LOGE("智能绕圈时发生未知异常");
        return CIRCLE_ERROR_MEMORY_ACCESS;
    }
    
    return CIRCLE_ERROR_NONE;
}

// 循环绕圈的函数（优化版）
void* circle_loopThreadOptimized(void* arg) {
    LOGI("开始智能绕圈循环线程");
    
    int errorCount = 0;
    const int MAX_ERROR_COUNT = 10;
    
    while (!circle_shouldStop) {
        try {
            int result = circle_aroundPlayerOptimized();
            
            if (result != CIRCLE_ERROR_NONE) {
                errorCount++;
                LOGE("绕圈函数返回错误: %d，错误次数: %d", result, errorCount);
                
                if (errorCount >= MAX_ERROR_COUNT) {
                    LOGE("错误次数达到上限 %d，停止绕圈", MAX_ERROR_COUNT);
                    break;
                }
                
                // 错误时等待更长时间
                usleep(100000); // 100毫秒
            } else {
                errorCount = 0; // 成功时重置错误计数
                usleep(50000); // 每0.05秒检查一次（50毫秒）
            }
        } catch (...) {
            errorCount++;
            LOGE("绕圈线程发生异常，错误次数: %d", errorCount);
            
            if (errorCount >= MAX_ERROR_COUNT) {
                LOGE("异常次数达到上限 %d，停止绕圈", MAX_ERROR_COUNT);
                break;
            }
            
            usleep(100000); // 错误时等待更长时间
        }
    }
    
    LOGI("智能绕圈循环线程结束");
    return nullptr;
}

// JNI函数：设置动态碰撞箱目标值
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TestUi_setCircleHitboxTarget(JNIEnv *env, jobject thiz, jfloat targetValue) {
    try {
        circle_dynamicHitboxTarget = targetValue;
        LOGI("设置绕圈碰撞箱目标值为: %.1f", circle_dynamicHitboxTarget);
    } catch (...) {
        LOGE("设置碰撞箱目标值时发生异常");
    }
}

// 停止循环
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TestUi_stopts(JNIEnv *env, jobject thiz) {
    try {
        LOGI("停止绕圈功能");
        circle_shouldStop = true;
    } catch (...) {
        LOGE("停止绕圈功能时发生异常");
    }
}

// JNI导出函数 - 开始循环绕圈（优化版）
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TestUi_startts(JNIEnv *env, jobject thiz) {
    try {
        LOGI("启动智能绕圈功能");
        circle_shouldStop = false;
        
        // 创建新线程进行循环绕圈
        pthread_t circle_thread;
        int threadResult = pthread_create(&circle_thread, nullptr, circle_loopThreadOptimized, nullptr);
        
        if (threadResult != 0) {
            LOGE("创建绕圈线程失败: %d", threadResult);
            return;
        }
        
        threadResult = pthread_detach(circle_thread);
        if (threadResult != 0) {
            LOGE("分离绕圈线程失败: %d", threadResult);
        }
        
    } catch (...) {
        LOGE("启动绕圈功能时发生异常");
    }
}

// JNI导出函数 - 单次绕圈（优化版）
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TestUi_autoModifyHiboxByPosition(JNIEnv *env, jobject thiz) {
    try {
        LOGI("执行单次智能绕圈检查");
        int result = circle_aroundPlayerOptimized();
        
        if (result != CIRCLE_ERROR_NONE) {
            LOGW("单次绕圈检查失败，错误码: %d", result);
        }
    } catch (...) {
        LOGE("单次绕圈检查时发生异常");
    }
}