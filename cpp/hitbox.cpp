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

// 包含playerpos.h头文件
//#include "playerpos.h"

#define LOG_TAG "HitBoxNative"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

int handle2 = -1;
bool shouldStopLoop = false;

// 动态碰撞箱目标值，通过JNI设置
static float dynamicOldChainTarget = 5.2f; // 默认值
static float dynamicNewChainTarget = 5.2f; // 默认值
static float detectionDistance = 3.5f;     // 检测距离默认值

// ARM64标签清除掩码
constexpr uint64_t ARM64_TAG_MASK2 = 0x0000FFFFFFFFFFFFULL;

// 清除ARM64标签
inline uint64_t clean_pointer2(uint64_t addr) {
    return addr & ARM64_TAG_MASK2;
}

// 获取进程PID
inline int getPID(const char *packageName) {
    int id = -1;
    DIR *dir = opendir("/proc");
    if (!dir) return -1;

    struct dirent *entry;
    char filename[64];
    char cmdline[64];
    
    while ((entry = readdir(dir)) != NULL) {
        id = atoi(entry->d_name);
        if (id > 0) {
            snprintf(filename, sizeof(filename), "/proc/%d/cmdline", id);
            FILE *fp = fopen(filename, "r");
            if (fp) {
                fgets(cmdline, sizeof(cmdline), fp);
                fclose(fp);
                if (strcmp(packageName, cmdline) == 0) {
                    closedir(dir);
                    return id;
                }
            }
        }
    }
    closedir(dir);
    return -1;
}

// 获取bss段基址
inline uint64_t getbss(int pid, const char *module_name) {
    char filename[64];
    char line[1024];
    snprintf(filename, sizeof(filename), "/proc/%d/maps", pid);
    FILE *fp = fopen(filename, "r");
    if (!fp) return 0;

    uint64_t addr = 0;
    bool is_module = false;
    while (fgets(line, sizeof(line), fp)) {
        if (strstr(line, module_name)) {
            is_module = true;
        }
        if (is_module && strstr(line, "[anon:.bss]")) {
            sscanf(line, "%lx", &addr);
            break;
        }
    }
    fclose(fp);
    return addr;
}

// 64位指针读取（带标签清除）
inline uint64_t lsp64(uint64_t addr) {
    if (addr == 0) {
        return 0;
    }
    
    uint64_t var = 0;
    ssize_t result = pread64(handle2, &var, sizeof(var), addr);
    if (result != sizeof(var)) {
        return 0;
    }
    
    return clean_pointer2(var);
}

// FLOAT类型写入
inline int WriteAddress_FLOAT(uint64_t addr, float value) {
    if (addr == 0) {
        return -1;
    }
    
    ssize_t result = pwrite64(handle2, &value, sizeof(value), addr);
    if (result != sizeof(value)) {
        return -1;
    }
    return 0;
}

// 读取FLOAT值
inline float ReadAddress_FLOAT(uint64_t addr) {
    if (addr == 0) {
        return 0.0f;
    }
    
    float value = 0.0f;
    ssize_t result = pread64(handle2, &value, sizeof(value), addr);
    if (result != sizeof(value)) {
        return 0.0f;
    }
    return value;
}

// 新指针链：libminecraftpe.so:bss[0]+D07C8->28->48->0->2E8->1C
uint64_t getPlayerHitboxAddress_New(uint64_t base, int playerIndex) {
    if (base == 0) {
        return 0;
    }
    
    uint64_t currentAddr = base;
    
    uint64_t addr1 = currentAddr + 0xD07C8;
    currentAddr = lsp64(addr1);
    if (currentAddr == 0) {
        return 0;
    }
    
    uint64_t addr2 = currentAddr + 0x28;
    currentAddr = lsp64(addr2);
    if (currentAddr == 0) {
        return 0;
    }
    
    uint64_t addr3 = currentAddr + 0x48;
    currentAddr = lsp64(addr3);
    if (currentAddr == 0) {
        return 0;
    }
    
    uint64_t entityOffset = 0x10 * playerIndex;
    uint64_t addr4 = currentAddr + entityOffset;
    currentAddr = lsp64(addr4);
    if (currentAddr == 0) {
        return 0;
    }
    
    uint64_t addr5 = currentAddr + 0x2E8;
    currentAddr = lsp64(addr5);
    if (currentAddr == 0) {
        return 0;
    }
    
    uint64_t finalAddr = currentAddr + 0x1C;
    
    return finalAddr;
}

// 旧指针链：libminecraftpe.so:bss[0]+86800->1C8->230->10*i->2E8->18
uint64_t getPlayerHitboxAddress_Old(uint64_t base, int playerIndex) {
    if (base == 0) {
        return 0;
    }
    
    uint64_t currentAddr = base;
    
    uint64_t addr1 = currentAddr + 0x86800;
    currentAddr = lsp64(addr1);
    if (currentAddr == 0) {
        return 0;
    }
    
    uint64_t addr2 = currentAddr + 0x1C8;
    currentAddr = lsp64(addr2);
    if (currentAddr == 0) {
        return 0;
    }
    
    uint64_t addr3 = currentAddr + 0x230;
    currentAddr = lsp64(addr3);
    if (currentAddr == 0) {
        return 0;
    }
    
    uint64_t entityOffset = 0x10 * playerIndex;
    uint64_t addr4 = currentAddr + entityOffset;
    currentAddr = lsp64(addr4);
    if (currentAddr == 0) {
        return 0;
    }
    
    uint64_t addr5 = currentAddr + 0x2E8;
    currentAddr = lsp64(addr5);
    if (currentAddr == 0) {
        return 0;
    }
    
    uint64_t finalAddr = currentAddr + 0x18;
    
    return finalAddr;
}

// 获取玩家自己的X碰撞箱地址（索引0）
uint64_t getSelfXHitboxAddress(uint64_t base) {
    if (base == 0) {
        return 0;
    }
    
    uint64_t currentAddr = base;
    
    uint64_t addr1 = currentAddr + 0x86800;
    currentAddr = lsp64(addr1);
    if (currentAddr == 0) {
        return 0;
    }
    
    uint64_t addr2 = currentAddr + 0x1C8;
    currentAddr = lsp64(addr2);
    if (currentAddr == 0) {
        return 0;
    }
    
    uint64_t addr3 = currentAddr + 0x230;
    currentAddr = lsp64(addr3);
    if (currentAddr == 0) {
        return 0;
    }
    
    currentAddr = lsp64(currentAddr);
    if (currentAddr == 0) {
        return 0;
    }
    
    uint64_t addr5 = currentAddr + 0x2E8;
    currentAddr = lsp64(addr5);
    if (currentAddr == 0) {
        return 0;
    }
    
    return currentAddr + 0x18;
}

// 获取指定玩家索引的X碰撞箱地址
uint64_t getPlayerXHitboxAddress(uint64_t base, int playerIndex) {
    if (base == 0) {
        return 0;
    }
    
    uint64_t currentAddr = base;
    
    uint64_t addr1 = currentAddr + 0x86800;
    currentAddr = lsp64(addr1);
    if (currentAddr == 0) {
        return 0;
    }
    
    uint64_t addr2 = currentAddr + 0x1C8;
    currentAddr = lsp64(addr2);
    if (currentAddr == 0) {
        return 0;
    }
    
    uint64_t addr3 = currentAddr + 0x230;
    currentAddr = lsp64(addr3);
    if (currentAddr == 0) {
        return 0;
    }
    
    uint64_t addr4 = currentAddr + (0x10 * playerIndex);
    currentAddr = lsp64(addr4);
    if (currentAddr == 0) {
        return 0;
    }
    
    uint64_t addr5 = currentAddr + 0x2E8;
    currentAddr = lsp64(addr5);
    if (currentAddr == 0) {
        return 0;
    }
    
    return currentAddr + 0x18;
}

// 获取玩家Y坐标地址
uint64_t getPlayerYAddress(uint64_t xHitboxAddr) {
    return xHitboxAddr - 0x14;
}

// 获取玩家X坐标地址
uint64_t getPlayerXAddress(uint64_t xHitboxAddr) {
    return xHitboxAddr - 0x18;
}

// 获取玩家Z坐标地址
uint64_t getPlayerZAddress(uint64_t xHitboxAddr) {
    return xHitboxAddr - 0x10;
}

// 计算两个坐标点之间的距离
inline float calculateDistance(float x1, float y1, float z1, float x2, float y2, float z2) {
    float dx = x1 - x2;
    float dy = y1 - y2;
    float dz = z1 - z2;
    return std::sqrt(dx * dx + dy * dy + dz * dz);
}

// 根据玩家位置自动修改碰撞箱
bool autoModifyHitboxByPosition() {
    int ipid = getPID("com.netease.mc.m4399");
    if (ipid == -1) {
        LOGI("未找到目标进程");
        return false;
    }

    char lj[64];
    snprintf(lj, sizeof(lj), "/proc/%d/mem", ipid);
    handle2 = open(lj, O_RDWR);
    if (handle2 <= 0) {
        LOGE("打开进程内存失败");
        return false;
    }

    uint64_t base = getbss(ipid, "libminecraftpe.so");
    if (base == 0) {
        LOGE("获取基址失败");
        close(handle2);
        return false;
    }

    int oldChainModified = 0;
    int newChainModified = 0;
    
    // 读取自己的位置
    uint64_t selfXHitboxAddr = getSelfXHitboxAddress(base);
    if (selfXHitboxAddr == 0) {
        LOGE("获取自身位置失败");
        close(handle2);
        return false;
    }
    
    uint64_t selfXAddr = getPlayerXAddress(selfXHitboxAddr);
    uint64_t selfYAddr = getPlayerYAddress(selfXHitboxAddr);
    uint64_t selfZAddr = getPlayerZAddress(selfXHitboxAddr);
    
    float selfX = ReadAddress_FLOAT(selfXAddr);
    float selfY = ReadAddress_FLOAT(selfYAddr);
    float selfZ = ReadAddress_FLOAT(selfZAddr);
    
    LOGI("自身位置: X=%.2f, Y=%.2f, Z=%.2f, 检测距离: %.2f", selfX, selfY, selfZ, detectionDistance);
    
    // 扫描其他玩家（从1开始，排除自己）
    for (int i = 1; i <= 50; i++) {
        uint64_t playerXHitboxAddr = getPlayerXHitboxAddress(base, i);
        if (playerXHitboxAddr == 0) {
            continue;
        }
        
        // 读取其他玩家位置
        uint64_t playerXAddr = getPlayerXAddress(playerXHitboxAddr);
        uint64_t playerYAddr = getPlayerYAddress(playerXHitboxAddr);
        uint64_t playerZAddr = getPlayerZAddress(playerXHitboxAddr);
        
        float playerX = ReadAddress_FLOAT(playerXAddr);
        float playerY = ReadAddress_FLOAT(playerYAddr);
        float playerZ = ReadAddress_FLOAT(playerZAddr);
        
        // 计算距离
        float distance = calculateDistance(selfX, selfY, selfZ, playerX, playerY, playerZ);
        
        // 如果距离小于检测距离阈值，修改碰撞箱
        if (distance < detectionDistance && distance > 0.1f) {
            LOGI("发现附近玩家[%d]，距离: %.2f，修改碰撞箱", i, distance);
            
            // 修改旧指针链：只修改原始值为0.6的地址
            uint64_t oldHitboxAddr = getPlayerHitboxAddress_Old(base, i);
            if (oldHitboxAddr != 0) {
                float oldValue = ReadAddress_FLOAT(oldHitboxAddr);
                // 只修改原始值为0.6的地址
                if (std::abs(oldValue - 0.6f) < 0.001f) {
                    if (WriteAddress_FLOAT(oldHitboxAddr, dynamicOldChainTarget) == 0) {
                        oldChainModified++;
                        LOGI("修改旧链碰撞箱[%d]: %.1f -> %.1f", i, oldValue, dynamicOldChainTarget);
                    }
                }
            }
            
            // 修改新指针链：只修改原始值为1.8的地址
            uint64_t newHitboxAddr = getPlayerHitboxAddress_New(base, i);
            if (newHitboxAddr != 0) {
                float newValue = ReadAddress_FLOAT(newHitboxAddr);
                // 只修改原始值为1.8的地址
                if (std::abs(newValue - 1.8f) < 0.001f) {
                    if (WriteAddress_FLOAT(newHitboxAddr, dynamicNewChainTarget) == 0) {
                        newChainModified++;
                        LOGI("修改新链碰撞箱[%d]: %.1f -> %.1f", i, newValue, dynamicNewChainTarget);
                    }
                }
            }
        }
    }

    close(handle2);
    
    if (oldChainModified > 0 || newChainModified > 0) {
        LOGI("碰撞箱修改完成: 旧链%d个, 新链%d个", oldChainModified, newChainModified);
    }
    
    return (oldChainModified + newChainModified) > 0;
}

// 循环检查并修改的函数
void* loopModifyThread(void* arg) {
    LOGI("自动修改线程启动");
    while (!shouldStopLoop) {
        autoModifyHitboxByPosition();
        sleep(1); // 每1秒检查一次
    }
    LOGI("自动修改线程停止");
    return nullptr;
}

// JNI函数：设置检测距离
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_HitBoxNative_setDetectionDistance(JNIEnv *env, jclass clazz, jfloat distance) {
    detectionDistance = distance;
    LOGI("设置检测距离: %.2f", detectionDistance);
}

// JNI函数：设置动态碰撞箱目标值
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_HitBoxNative_setHitboxTargets(JNIEnv *env, jclass clazz, jfloat oldChainTarget, jfloat newChainTarget) {
    dynamicOldChainTarget = oldChainTarget;
    dynamicNewChainTarget = newChainTarget;
    LOGI("设置碰撞箱目标值: 旧链=%.2f, 新链=%.2f", dynamicOldChainTarget, dynamicNewChainTarget);
}

// JNI函数：单独设置旧链目标值
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_HitBoxNative_setOldChainTarget(JNIEnv *env, jclass clazz, jfloat targetValue) {
    dynamicOldChainTarget = targetValue;
    LOGI("设置旧链碰撞箱目标值为: %.2f", dynamicOldChainTarget);
}

// JNI函数：单独设置新链目标值
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_HitBoxNative_setNewChainTarget(JNIEnv *env, jclass clazz, jfloat targetValue) {
    dynamicNewChainTarget = targetValue;
    LOGI("设置新链碰撞箱目标值为: %.2f", dynamicNewChainTarget);
}

// JNI函数：开始自动修改
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_HitBoxNative_startAutoModify(JNIEnv *env, jclass clazz) {
    shouldStopLoop = false;
    
    // 创建新线程进行循环修改
    pthread_t thread;
    pthread_create(&thread, nullptr, loopModifyThread, nullptr);
    pthread_detach(thread);
    
    LOGI("启动自动碰撞箱修改");
}

// JNI函数：停止自动修改
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_HitBoxNative_stopAutoModify(JNIEnv *env, jclass clazz) {
    shouldStopLoop = true;
    LOGI("停止自动碰撞箱修改");
}

// JNI函数：单次修改
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_HitBoxNative_autoModifyHitboxByPosition(JNIEnv *env, jclass clazz) {
    LOGI("执行单次碰撞箱修改");
    autoModifyHitboxByPosition();
}