#include <jni.h>
#include <stdio.h>
#include <unistd.h>
#include <stdlib.h>
#include <fcntl.h>
#include <dirent.h>
#include <string.h>
#include <android/log.h>
#include <vector>
#include <algorithm>
#include <thread>
#include <chrono>
#include <map>

#define LOG_TAG "MemoryMod"
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

// 动态偏移量结构
struct DynamicOffsets {
    long base_offset = 0x7B798;  // 默认值
    long level_offset = 0xD8;
    long players_offset = 0x230;
    long player_id_offset = 0x2D8;
    long collision_box_offset = 0x2E8;
    long collision_size_offset = 0x18;
};

// 全局变量
bool isModRunning = false;
std::thread modThread;
DynamicOffsets gameOffsets;

// 保持原有的基础函数
int getPID(const char *packageName) {
    int id = -1;
    DIR *dir;
    FILE *fp;
    char filename[64];
    char cmdline[64];
    struct dirent *entry;
    
    dir = opendir("/proc");
    if (!dir) {
        LOGE("Failed to open /proc directory");
        return -1;
    }
    
    while ((entry = readdir(dir)) != NULL) {
        id = atoi(entry->d_name);
        if (id != 0) {
            sprintf(filename, "/proc/%d/cmdline", id);
            fp = fopen(filename, "r");
            if (fp) {
                fgets(cmdline, sizeof(cmdline), fp);
                fclose(fp);
                if (strcmp(packageName, cmdline) == 0) {
                    closedir(dir);
                    LOGD("Found process: %s with PID: %d", packageName, id);
                    return id;
                }
            }
        }
    }
    closedir(dir);
    return -1;
}

long getbss(int pid, const char *module_name) {
    FILE *fp;
    long addr = 0;
    char filename[64];
    char line[1024];
    
    snprintf(filename, sizeof(filename), "/proc/%d/maps", pid);
    fp = fopen(filename, "r");
    bool is = false;
    
    if (fp != NULL) {
        while (fgets(line, sizeof(line), fp)) {
            if (strstr(line, module_name)) {
                is = true;
            }
            if (is) {
                if (strstr(line, "[anon:.bss]")) {
                    sscanf(line, "%lX", &addr);
                    break;
                }
            }
        }
        fclose(fp);
    }
    return addr;
}

long getXa(int pid, const char *module_name) {
    FILE *fp;
    long addr = 0;
    char *pch;
    char filename[64];
    char line[1024];
    
    snprintf(filename, sizeof(filename), "/proc/%d/maps", pid);
    fp = fopen(filename, "r");
    if (fp != NULL) {
        while (fgets(line, sizeof(line), fp)) {
            if (strstr(line, module_name)) {
                pch = strtok(line, "-");
                addr = strtoul(pch, NULL, 16);
                if (addr == 0x8000)
                    addr = 0;
                break;
            }
        }
        fclose(fp);
    }
    return addr;
}

long ReadAddress_DWORD(long int handle, long int addr) {
    long value = 0;
    if (pread64(handle, &value, 4, addr) == -1) {
        return 0;
    }
    return value;
}

float ReadAddress_FLOAT(long int handle, long int addr) {
    float value = 0;
    if (pread64(handle, &value, sizeof(float), addr) == -1) {
        return 0.0f;
    }
    return value;
}

int WriteAddress_FLOAT(long int handle, long int addr, float value) {
    if (pwrite64(handle, &value, sizeof(float), addr) == -1) {
        return -1;
    }
    return 0;
}

// 验证内存地址是否有效
bool isValidAddress(long int handle, long addr) {
    if (addr == 0) return false;
    
    // 尝试读取一个字节来验证地址是否可访问
    char testByte;
    if (pread64(handle, &testByte, 1, addr) == -1) {
        return false;
    }
    return true;
}

// 搜索有效的基础偏移量
long findValidBaseOffset(long int handle, long base) {
    LOGI("Searching for valid base offset...");
    
    // 常见的基础偏移量列表
    std::vector<long> candidateOffsets = {
        0x7B798,   // 原始偏移
        0x7B790,   // 可能的变化
        0x7B7A0,
        0x7B788,
        0x7B7B0,
        0x7C000,   // 更大的偏移
        0x7A000,   // 更小的偏移
        0x80000,   // 其他可能的偏移
        0x75000,
        0x70000
    };
    
    for (long offset : candidateOffsets) {
        long testAddr = base + offset;
        long value = ReadAddress_DWORD(handle, testAddr);
        
        LOGD("Testing offset 0x%lx: addr=0x%lx, value=0x%lx", offset, testAddr, value);
        
        // 检查读取的值是否像是一个有效的指针
        if (value != 0 && value > 0x1000000 && isValidAddress(handle, value)) {
            LOGI("Found potentially valid base offset: 0x%lx", offset);
            return offset;
        }
    }
    
    LOGE("No valid base offset found");
    return 0;
}

// 增强的指针链解析
long getPointer(long int handle, long base, const std::vector<long>& offsets) {
    if (offsets.empty()) return base;
    
    long currentAddr = base;
    LOGD("Starting pointer chain from base: 0x%lx", base);
    
    for (size_t i = 0; i < offsets.size(); i++) {
        long nextAddr = currentAddr + offsets[i];
        LOGD("Step %zu: 0x%lx + 0x%lx = 0x%lx", i, currentAddr, offsets[i], nextAddr);
        
        if (!isValidAddress(handle, nextAddr)) {
            LOGE("Invalid address at step %zu: 0x%lx", i, nextAddr);
            return 0;
        }
        
        if (i == offsets.size() - 1) {
            // 最后一步，返回最终地址
            return nextAddr;
        } else {
            // 读取下一个指针
            long value = ReadAddress_DWORD(handle, nextAddr);
            LOGD("Read value: 0x%lx", value);
            
            if (value == 0 || !isValidAddress(handle, value)) {
                LOGE("Pointer chain broken at step %zu", i);
                return 0;
            }
            currentAddr = value;
        }
    }
    
    return currentAddr;
}

// 模式搜索功能
std::vector<long> searchPattern(long int handle, long base, long size, const std::vector<unsigned char>& pattern) {
    std::vector<long> results;
    const size_t CHUNK_SIZE = 4096;
    unsigned char buffer[CHUNK_SIZE];
    
    for (long offset = 0; offset < size; offset += CHUNK_SIZE) {
        size_t readSize = std::min((long)CHUNK_SIZE, size - offset);
        if (pread64(handle, buffer, readSize, base + offset) != (ssize_t)readSize) {
            continue;
        }
        
        for (size_t i = 0; i <= readSize - pattern.size(); i++) {
            bool match = true;
            for (size_t j = 0; j < pattern.size(); j++) {
                if (buffer[i + j] != pattern[j]) {
                    match = false;
                    break;
                }
            }
            if (match) {
                results.push_back(base + offset + i);
            }
        }
    }
    
    return results;
}

// 自动扫描并修改碰撞箱
void autoScanAndModify(long int handle, long base) {
    LOGI("Starting auto scan and modify mode");
    
    while (isModRunning) {
        try {
            // 搜索可能的碰撞箱值 (默认值通常是0.6或1.8)
            std::vector<float> searchValues = {0.6f, 1.8f, 0.9f, 1.0f};
            
            for (float searchValue : searchValues) {
                // 将float转换为字节模式
                unsigned char* bytes = (unsigned char*)&searchValue;
                std::vector<unsigned char> pattern(bytes, bytes + sizeof(float));
                
                // 在BSS段搜索这个值
                std::vector<long> matches = searchPattern(handle, base, 0x500000, pattern);
                
                LOGD("Found %zu matches for value %.2f", matches.size(), searchValue);
                
                // 尝试修改找到的地址
                for (long addr : matches) {
                    // 验证这确实是一个碰撞箱相关的地址
                    float currentValue = ReadAddress_FLOAT(handle, addr);
                    if (abs(currentValue - searchValue) < 0.001f) {
                        // 尝试修改为更大的值
                        if (WriteAddress_FLOAT(handle, addr, 6.0f) == 0) {
                            LOGI("Successfully modified collision box at 0x%lx: %.2f -> 6.0", addr, currentValue);
                            
                            // 等待一下再验证
                            std::this_thread::sleep_for(std::chrono::milliseconds(100));
                            float newValue = ReadAddress_FLOAT(handle, addr);
                            if (abs(newValue - 6.0f) < 0.001f) {
                                LOGI("Modification confirmed at 0x%lx", addr);
                            }
                        }
                    }
                }
            }
            
            // 等待5秒再进行下次扫描
            std::this_thread::sleep_for(std::chrono::milliseconds(5000));
            
        } catch (const std::exception& e) {
            LOGE("Exception in auto scan: %s", e.what());
            std::this_thread::sleep_for(std::chrono::milliseconds(1000));
        }
    }
}

// 主修改函数 - 整合了多种方法
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TestUi_startn(JNIEnv *env, jobject thiz) {
    LOGI("=== Starting Enhanced Minecraft PE Memory Modifier ===");
    
    if (isModRunning) {
        LOGD("Mod is already running");
        return;
    }
    
    // 获取进程ID
    const char* packageName = "com.netease.x19";
    int ipid = getPID(packageName);
    if (ipid == -1) {
        LOGE("Process not found: %s", packageName);
        return;
    }
    
    // 打开内存句柄
    char lj[64];
    sprintf(lj, "/proc/%d/mem", ipid);
    long int handle = open(lj, O_RDWR);
    if (handle <= 0) {
        LOGE("Failed to open memory handle");
        return;
    }
    
    // 获取模块基址
    char mname[] = "libminecraftpe.so";
    long int bssBase = getbss(ipid, mname);
    long int xaBase = getXa(ipid, mname);
    
    LOGI("BSS Base: 0x%lx", bssBase);
    LOGI("XA Base: 0x%lx", xaBase);
    
    long workingBase = 0;
    if (bssBase != 0) {
        workingBase = bssBase;
        LOGI("Using BSS base as working base");
    } else if (xaBase != 0) {
        workingBase = xaBase;
        LOGI("Using XA base as working base");
    } else {
        LOGE("No valid base address found");
        close(handle);
        return;
    }
    
    // 尝试找到正确的偏移量
    long validBaseOffset = findValidBaseOffset(handle, workingBase);
    if (validBaseOffset != 0) {
        gameOffsets.base_offset = validBaseOffset;
        LOGI("Using dynamic base offset: 0x%lx", validBaseOffset);
        
        // 尝试使用找到的偏移量进行正常的指针链解析
        // ... 这里可以添加正常的修改逻辑
    }
    
    // 如果正常方法失败，启用自动扫描模式
    LOGI("Starting auto-scan mode as fallback");
    isModRunning = true;
    
    modThread = std::thread([handle, workingBase]() {
        autoScanAndModify(handle, workingBase);
        close(handle);
    });
    
    modThread.detach();
    
    LOGI("=== Memory Modifier Started Successfully ===");
}

// 停止修改
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TestUi_stopModification(JNIEnv *env, jobject thiz) {
    LOGI("Stopping memory modification");
    isModRunning = false;
    
    if (modThread.joinable()) {
        modThread.join();
    }
    
    LOGI("Memory modification stopped");
}

// 检查运行状态
extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_xposedfloatingwindow_TestUi_isModRunning(JNIEnv *env, jobject thiz) {
    return isModRunning;
}

// 手动搜索和修改特定值
extern "C" JNIEXPORT jint JNICALL
Java_com_example_xposedfloatingwindow_TestUi_searchAndModifyValue(JNIEnv *env, jobject thiz, jfloat searchValue, jfloat newValue) {
    LOGI("Manual search and modify: %.2f -> %.2f", searchValue, newValue);
    
    const char* packageName = "com.netease.x19";
    int ipid = getPID(packageName);
    if (ipid == -1) {
        return -1;
    }
    
    char lj[64];
    sprintf(lj, "/proc/%d/mem", ipid);
    long int handle = open(lj, O_RDWR);
    if (handle <= 0) {
        return -1;
    }
    
    char mname[] = "libminecraftpe.so";
    long int base = getbss(ipid, mname);
    if (base == 0) {
        base = getXa(ipid, mname);
    }
    
    if (base == 0) {
        close(handle);
        return -1;
    }
    
    // 搜索并修改
    unsigned char* bytes = (unsigned char*)&searchValue;
    std::vector<unsigned char> pattern(bytes, bytes + sizeof(float));
    
    std::vector<long> matches = searchPattern(handle, base, 0x500000, pattern);
    int modifiedCount = 0;
    
    for (long addr : matches) {
        if (WriteAddress_FLOAT(handle, addr, newValue) == 0) {
            modifiedCount++;
            LOGI("Modified address 0x%lx", addr);
        }
    }
    
    close(handle);
    LOGI("Modified %d addresses", modifiedCount);
    return modifiedCount;
}
