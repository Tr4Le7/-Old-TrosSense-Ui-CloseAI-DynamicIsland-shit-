// memory_mod.h
#ifndef FOV_H
#define FOV_H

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

static int memory_handle6 = -1;

// ARM64标签清除掩码
constexpr uint64_t ARM64_TAG_MASK6 = 0x0000FFFFFFFFFFFFULL;

// 清除ARM64标签
inline uint64_t clean_pointer6(uint64_t addr6) {
    return addr6 & ARM64_TAG_MASK6;
}

// 获取进程PID
inline int getPID6(const char *packageName6) {
    int pid6 = -1;
    DIR *dir6 = opendir("/proc");
    if (!dir6) return -1;

    struct dirent *entry6;
    char filename6[64];
    char cmdline6[64];
    
    while ((entry6 = readdir(dir6)) != NULL) {
        pid6 = atoi(entry6->d_name);
        if (pid6 > 0) {
            snprintf(filename6, sizeof(filename6), "/proc/%d/cmdline", pid6);
            FILE *fp6 = fopen(filename6, "r");
            if (fp6) {
                fgets(cmdline6, sizeof(cmdline6), fp6);
                fclose(fp6);
                if (strcmp(packageName6, cmdline6) == 0) {
                    closedir(dir6);
                    return pid6;
                }
            }
        }
    }
    closedir(dir6);
    return -1;
}

// 获取bss段基址
inline uint64_t getbss6(int pid6, const char *module_name6) {
    char filename6[64];
    char line6[1024];
    snprintf(filename6, sizeof(filename6), "/proc/%d/maps", pid6);
    FILE *fp6 = fopen(filename6, "r");
    if (!fp6) return 0;

    uint64_t addr6 = 0;
    bool is_module6 = false;
    while (fgets(line6, sizeof(line6), fp6)) {
        if (strstr(line6, module_name6)) {
            is_module6 = true;
        }
        if (is_module6 && strstr(line6, "[anon:.bss]")) {
            sscanf(line6, "%lx", &addr6);
            break;
        }
    }
    fclose(fp6);
    return addr6;
}

// 64位指针读取（带标签清除）
inline uint64_t read_pointer6(uint64_t addr6) {
    if (addr6 == 0) {
        LOGE("尝试读取空地址");
        return 0;
    }
    
    uint64_t value6 = 0;
    ssize_t result6 = pread64(memory_handle6, &value6, sizeof(value6), addr6);
    if (result6 != sizeof(value6)) {
        LOGE("读取地址 0x%lx 失败, 错误: %s", addr6, strerror(errno));
        return 0;
    }
    
    // 清除ARM64标签
    uint64_t cleaned6 = clean_pointer6(value6);
    if (cleaned6 != value6) {
        LOGI("清除指针标签: 0x%lx -> 0x%lx", value6, cleaned6);
    }
    
    return cleaned6;
}

// 读取float值
inline float ReadAddress_FLOAT6(uint64_t addr6) {
    if (addr6 == 0) {
        LOGE("尝试读取空地址");
        return 0.0f;
    }
    
    float value6 = 0.0f;
    ssize_t result6 = pread64(memory_handle6, &value6, sizeof(value6), addr6);
    if (result6 != sizeof(value6)) {
        LOGE("读取地址 0x%lx 失败, 错误: %s", addr6, strerror(errno));
        return 0.0f;
    }
    return value6;
}

// 新指针链：libminecraftpe.so:bss[0]+86800->158->190->-E0->3C8->E0
inline uint64_t getTargetAddress6(uint64_t base6) {
    if (base6 == 0) {
        LOGE("基址为0");
        return 0;
    }
    
    uint64_t current_addr6 = base6;
    
    // 第一级: base + 0x86800
    uint64_t addr1_6 = current_addr6 + 0x86800;
    current_addr6 = read_pointer6(addr1_6);
    if (current_addr6 == 0) {
        LOGE("第一级指针失败: 0x%lx", addr1_6);
        return 0;
    }
    
    // 第二级: + 0x158
    uint64_t addr2_6 = current_addr6 + 0x158;
    current_addr6 = read_pointer6(addr2_6);
    if (current_addr6 == 0) {
        LOGE("第二级指针失败: 0x%lx", addr2_6);
        return 0;
    }
    
    // 第三级: + 0x190
    uint64_t addr3_6 = current_addr6 + 0x190;
    current_addr6 = read_pointer6(addr3_6);
    if (current_addr6 == 0) {
        LOGE("第三级指针失败: 0x%lx", addr3_6);
        return 0;
    }
    
    // 第四级: - 0xE0
    uint64_t addr4_6 = current_addr6 - 0xE0;
    current_addr6 = read_pointer6(addr4_6);
    if (current_addr6 == 0) {
        LOGE("第四级指针失败: 0x%lx", addr4_6);
        return 0;
    }
    
    // 第五级: + 0x3C8
    uint64_t addr5_6 = current_addr6 + 0x3C8;
    current_addr6 = read_pointer6(addr5_6);
    if (current_addr6 == 0) {
        LOGE("第五级指针失败: 0x%lx", addr5_6);
        return 0;
    }
    
    // 最终偏移: + 0xE0
    uint64_t final_addr6 = current_addr6 + 0xE0;
    
    return final_addr6;
}

// 读取目标float值
inline bool readTargetFloat6() {
    LOGI("=== 开始读取目标float值 ===");
    
    int pid6 = getPID6("com.netease.x19");
    if (pid6 == -1) {
        LOGE("未找到游戏进程");
        return false;
    }

    char mem_path6[64];
    snprintf(mem_path6, sizeof(mem_path6), "/proc/%d/mem", pid6);
    memory_handle6 = open(mem_path6, O_RDONLY);
    if (memory_handle6 <= 0) {
        LOGE("无法打开进程内存");
        return false;
    }

    // 读取基址
    uint64_t base6 = getbss6(pid6, "libminecraftpe.so");
    if (base6 == 0) {
        LOGE("基址获取失败");
        close(memory_handle6);
        return false;
    }

    // 获取目标地址
    uint64_t target_addr6 = getTargetAddress6(base6);
    if (target_addr6 == 0) {
        LOGE("获取目标地址失败");
        close(memory_handle6);
        return false;
    }
    
    // 读取当前float值
    float current_value6 = ReadAddress_FLOAT6(target_addr6);
    LOGI("🔍 目标float值: %f", current_value6);

    close(memory_handle6);
    LOGI("=== 读取完成 ===");
    return true;
}
#endif // MEMORY_MOD_H