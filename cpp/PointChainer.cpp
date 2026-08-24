#include "PointChainer.h"
#include <cstring>
#include <android/log.h>
#include <dlfcn.h>
#include <link.h>
#include <cstdio>
#include <cstdlib>
#include <string>
#include <vector>
#include <algorithm>
#include <cmath>
#include <sys/mman.h>
#include <unistd.h>
#include <fcntl.h>
#include <sys/stat.h>
#include <errno.h>

#define LOG_TAG "PointChainer"
#define LOGV(...) __android_log_print(ANDROID_LOG_VERBOSE, LOG_TAG, __VA_ARGS__)
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

PointChainer::PointChainer(const char* module_name) {
    if (module_name) {
        module_name_ = module_name;
        LOGI("PointChainer 初始化，模块名: %s", module_name);
    } else {
        LOGI("PointChainer 初始化，无模块名");
    }
}

void PointChainer::set_module_name(const char* module_name) {
    if (module_name) {
        module_name_ = module_name;
        LOGI("设置模块名: %s", module_name);
    }
}

uint64_t PointChainer::sanitize_address(uint64_t address) {
    return address & TAG_CLEAN_MASK;
}

bool PointChainer::is_valid_address(uint64_t address) {
    bool valid = (address != 0 && address >= 0x1000);
    return valid;
}

uint64_t PointChainer::read_ptr(uint64_t address) {
    if (!is_valid_address(address)) {
        return 0;
    }
    
    uint64_t value = 0;
    memcpy(&value, reinterpret_cast<void*>(address), sizeof(uint64_t));
    uint64_t sanitized = sanitize_address(value);
    
    return sanitized;
}

uint32_t PointChainer::read_uint32(uint64_t address) {
    if (!is_valid_address(address)) {
        return 0;
    }
    
    uint32_t value = 0;
    memcpy(&value, reinterpret_cast<void*>(address), sizeof(uint32_t));
    
    return value;
}

uint64_t PointChainer::read_uint64(uint64_t address) {
    if (!is_valid_address(address)) {
        return 0;
    }
    
    uint64_t value = 0;
    memcpy(&value, reinterpret_cast<void*>(address), sizeof(uint64_t));
    
    return value;
}

float PointChainer::read_float(uint64_t address) {
    if (!is_valid_address(address)) {
        return 0.0f;
    }
    
    float value = 0.0f;
    memcpy(&value, reinterpret_cast<void*>(address), sizeof(float));
    
    return value;
}

uint64_t PointChainer::get_bss_base() {
    if (module_name_.empty()) {
        LOGE("未设置模块名");
        return 0;
    }
    
    LOGI("获取模块 %s 的BSS基址", module_name_.c_str());
    return get_bss_base_from_maps();
}

uint64_t PointChainer::get_bss_base_from_maps() {
    LOGI("从maps文件读取BSS基址...");
    
    FILE* maps_file = fopen("/proc/self/maps", "r");
    if (!maps_file) {
        LOGE("无法打开maps文件");
        return 0;
    }
    
    char line[1024];
    uint64_t bss_start = 0;
    uint64_t bss_end = 0;
    bool found_module = false;
    
    while (fgets(line, sizeof(line), maps_file)) {
        // 查找模块
        if (!found_module && strstr(line, module_name_.c_str())) {
            found_module = true;
        }
        
        // 找到模块后，查找BSS段
        if (found_module && strstr(line, "[anon:.bss]")) {
            if (sscanf(line, "%lx-%lx", &bss_start, &bss_end) == 2) {
                LOGI("找到模块 %s 的BSS段: 0x%lx - 0x%lx (大小: %zu KB)", 
                      module_name_.c_str(), bss_start, bss_end, 
                      (bss_end - bss_start) / 1024);
                break;
            }
        }
    }
    
    fclose(maps_file);
    
    if (bss_start == 0) {
        LOGI("未找到模块 %s 的BSS段", module_name_.c_str());
    }
    
    return bss_start;
}