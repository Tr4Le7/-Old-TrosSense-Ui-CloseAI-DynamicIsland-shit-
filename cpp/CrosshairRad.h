#ifndef CROSSHAIRRAD_H
#define CROSSHAIRRAD_H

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
#include <android/log.h>
#include <jni.h>

#define LOG_TAG "MemoryMod"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static int handle8 = -1;

// ARM64标签清除掩码
constexpr uint64_t ARM64_TAG_MASK8 = 0x0000FFFFFFFFFFFFULL;

// 清除ARM64标签
inline uint64_t clean_pointer8(uint64_t addr8) {
    return addr8 & ARM64_TAG_MASK8;
}

// 获取进程PID
inline int getPID8(const char *packageName8) {
    int id8 = -1;
    DIR *dir8 = opendir("/proc");
    if (!dir8) return -1;

    struct dirent *entry8;
    char filename8[64];
    char cmdline8[64];
    
    while ((entry8 = readdir(dir8)) != NULL) {
        id8 = atoi(entry8->d_name);
        if (id8 > 0) {
            snprintf(filename8, sizeof(filename8), "/proc/%d/cmdline", id8);
            FILE *fp8 = fopen(filename8, "r");
            if (fp8) {
                fgets(cmdline8, sizeof(cmdline8), fp8);
                fclose(fp8);
                if (strcmp(packageName8, cmdline8) == 0) {
                    closedir(dir8);
                    return id8;
                }
            }
        }
    }
    closedir(dir8);
    return -1;
}

// 获取bss段基址
inline uint64_t getbss8(int pid8, const char *module_name8) {
    char filename8[64];
    char line8[1024];
    snprintf(filename8, sizeof(filename8), "/proc/%d/maps", pid8);
    FILE *fp8 = fopen(filename8, "r");
    if (!fp8) return 0;

    uint64_t addr8 = 0;
    bool is_module8 = false;
    while (fgets(line8, sizeof(line8), fp8)) {
        if (strstr(line8, module_name8)) {
            is_module8 = true;
        }
        if (is_module8 && strstr(line8, "[anon:.bss]")) {
            sscanf(line8, "%lx", &addr8);
            break;
        }
    }
    fclose(fp8);
    return addr8;
}

// 64位指针读取（带标签清除）
inline uint64_t lsp648(uint64_t addr8) {
    if (addr8 == 0) {
        LOGE("尝试读取空地址");
        return 0;
    }
    
    uint64_t var8 = 0;
    ssize_t result8 = pread64(handle8, &var8, sizeof(var8), addr8);
    if (result8 != sizeof(var8)) {
        LOGE("读取地址 0x%lx 失败, 错误: %s", addr8, strerror(errno));
        return 0;
    }
    
    // 清除ARM64标签
    uint64_t cleaned8 = clean_pointer8(var8);
    if (cleaned8 != var8) {
        LOGI("清除指针标签: 0x%lx -> 0x%lx", var8, cleaned8);
    }
    
    return cleaned8;
}

// 读取FLOAT值
inline float ReadAddress_FLOAT8(uint64_t addr8) {
    if (addr8 == 0) {
        LOGE("尝试读取空地址");
        return 0.0f;
    }
    
    float value8 = 0.0f;
    ssize_t result8 = pread64(handle8, &value8, sizeof(value8), addr8);
    if (result8 != sizeof(value8)) {
        LOGE("读取地址 0x%lx 失败, 错误: %s", addr8, strerror(errno));
        return 0.0f;
    }
    return value8;
}

// 获取准星Y弧度地址
inline uint64_t getCrosshairYAddress(uint64_t base8) {
    if (base8 == 0) {
        LOGE("基址为0");
        return 0;
    }
    
    uint64_t currentAddr8 = base8;
    
    // 第一级: base + 0x86800
    uint64_t addr1 = currentAddr8 + 0x86800;
    currentAddr8 = lsp648(addr1);
    if (currentAddr8 == 0) {
        LOGE("第一级指针失败: 0x%lx", addr1);
        return 0;
    }
    
    // 第二级: + 0x178
    uint64_t addr2 = currentAddr8 + 0x178;
    currentAddr8 = lsp648(addr2);
    if (currentAddr8 == 0) {
        LOGE("第二级指针失败: 0x%lx", addr2);
        return 0;
    }
    
    // 第三级: + 0x90
    uint64_t addr3 = currentAddr8 + 0x90;
    currentAddr8 = lsp648(addr3);
    if (currentAddr8 == 0) {
        LOGE("第三级指针失败: 0x%lx", addr3);
        return 0;
    }
    
    // 第四级: + 0x118
    uint64_t addr4 = currentAddr8 + 0x118;
    currentAddr8 = lsp648(addr4);
    if (currentAddr8 == 0) {
        LOGE("第四级指针失败: 0x%lx", addr4);
        return 0;
    }
    
    // 第五级: + 0x68
    uint64_t addr5 = currentAddr8 + 0x68;
    currentAddr8 = lsp648(addr5);
    if (currentAddr8 == 0) {
        LOGE("第五级指针失败: 0x%lx", addr5);
        return 0;
    }
    
    // 第六级: + 0x0
    currentAddr8 = lsp648(currentAddr8);
    if (currentAddr8 == 0) {
        LOGE("第六级指针失败: 0x%lx", currentAddr8);
        return 0;
    }
    
    // 最终Y弧度偏移: + 0x4
    uint64_t finalAddr8 = currentAddr8 + 0x4;
    
    return finalAddr8;
}

// 获取准星XZ弧度地址
inline uint64_t getCrosshairXZAddress(uint64_t base8) {
    if (base8 == 0) {
        LOGE("基址为0");
        return 0;
    }
    
    uint64_t currentAddr8 = base8;
    
    // 第一级: base + 0x86800
    uint64_t addr1 = currentAddr8 + 0x86800;
    currentAddr8 = lsp648(addr1);
    if (currentAddr8 == 0) {
        LOGE("第一级指针失败: 0x%lx", addr1);
        return 0;
    }
    
    // 第二级: + 0x178
    uint64_t addr2 = currentAddr8 + 0x178;
    currentAddr8 = lsp648(addr2);
    if (currentAddr8 == 0) {
        LOGE("第二级指针失败: 0x%lx", addr2);
        return 0;
    }
    
    // 第三级: + 0x90
    uint64_t addr3 = currentAddr8 + 0x90;
    currentAddr8 = lsp648(addr3);
    if (currentAddr8 == 0) {
        LOGE("第三级指针失败: 0x%lx", addr3);
        return 0;
    }
    
    // 第四级: + 0x118
    uint64_t addr4 = currentAddr8 + 0x118;
    currentAddr8 = lsp648(addr4);
    if (currentAddr8 == 0) {
        LOGE("第四级指针失败: 0x%lx", addr4);
        return 0;
    }
    
    // 第五级: + 0x68
    uint64_t addr5 = currentAddr8 + 0x68;
    currentAddr8 = lsp648(addr5);
    if (currentAddr8 == 0) {
        LOGE("第五级指针失败: 0x%lx", addr5);
        return 0;
    }
    
    // 第六级: + 0x0
    currentAddr8 = lsp648(currentAddr8);
    if (currentAddr8 == 0) {
        LOGE("第六级指针失败: 0x%lx", currentAddr8);
        return 0;
    }
    
    // 最终XZ弧度偏移: + 0x8
    uint64_t finalAddr8 = currentAddr8 + 0x8;
    
    return finalAddr8;
}

// 读取准星弧度值
inline bool readCrosshairAngles() {
    LOGI("=== 开始读取准星弧度值 ===");
    
    int ipid8 = getPID8("com.netease.x19");
    if (ipid8 == -1) {
        LOGE("未找到游戏进程");
        return false;
    }

    char lj8[64];
    snprintf(lj8, sizeof(lj8), "/proc/%d/mem", ipid8);
    handle8 = open(lj8, O_RDWR);
    if (handle8 <= 0) {
        LOGE("无法打开进程内存");
        return false;
    }

    // 读取基址
    uint64_t base8 = getbss8(ipid8, "libminecraftpe.so");
    if (base8 == 0) {
        LOGE("基址获取失败");
        close(handle8);
        return false;
    }

    // 获取准星Y弧度地址
    uint64_t yAddr8 = getCrosshairYAddress(base8);
    if (yAddr8 == 0) {
        LOGE("获取准星Y弧度地址失败");
        close(handle8);
        return false;
    }
    
    // 获取准星XZ弧度地址
    uint64_t xzAddr8 = getCrosshairXZAddress(base8);
    if (xzAddr8 == 0) {
        LOGE("获取准星XZ弧度地址失败");
        close(handle8);
        return false;
    }
    
    // 读取Y弧度值
    float yAngle8 = ReadAddress_FLOAT8(yAddr8);
    LOGI("🎯 准星Y弧度: %.6f", yAngle8);
    
    // 读取XZ弧度值
    float xzAngle8 = ReadAddress_FLOAT8(xzAddr8);
    LOGI("🎯 准星XZ弧度: %.6f", xzAngle8);

    close(handle8);
    LOGI("=== 读取完成 ===");
    return true;
}

#endif // CROSSHAIR_READER_H