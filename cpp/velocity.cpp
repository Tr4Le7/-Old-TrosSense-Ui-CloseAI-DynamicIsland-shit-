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
#include <sys/ptrace.h>
#include <sys/wait.h>
#include <sys/uio.h>
#include <sys/mman.h>
#include <dlfcn.h>
#include <errno.h>

#define LOG_TAG "MemoryMod"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)

// ARM64标签清除掩码
constexpr uint64_t ARM64_TAG_MASK = 0x0000FFFFFFFFFFFFULL;

// 清除ARM64标签
inline uint64_t clean_pointer(uint64_t addr) {
    uint64_t cleaned = addr & ARM64_TAG_MASK;
    if (cleaned != addr) {
        LOGD("清除指针标签: 0x%lx -> 0x%lx", addr, cleaned);
    }
    return cleaned;
}

// ============= 更强大的内存访问方法 =============

// 方法1: 直接指针访问（优化版）
bool method1_direct_access(uint64_t addr, void* buffer, size_t size) {
    if (addr == 0 || buffer == nullptr || size == 0) {
        return false;
    }
    
    // 不检查maps，直接尝试访问
    try {
        void* ptr = reinterpret_cast<void*>(addr);
        memcpy(buffer, ptr, size);
        return true;
    } catch (...) {
        return false;
    }
}

// 方法2: 使用memfd创建映射
bool method2_mapped_access(uint64_t addr, void* buffer, size_t size) {
    if (addr == 0 || buffer == nullptr || size == 0) {
        return false;
    }
    
    // 尝试映射内存区域
    size_t page_size = sysconf(_SC_PAGESIZE);
    uint64_t aligned_addr = addr & ~(page_size - 1);
    uint64_t offset = addr - aligned_addr;
    size_t map_size = size + offset;
    
    void* mapped = mmap(nullptr, map_size, PROT_READ, MAP_PRIVATE | MAP_ANONYMOUS, -1, 0);
    if (mapped == MAP_FAILED) {
        return false;
    }
    
    // 尝试读取
    bool success = false;
    FILE* mem_fd = fopen("/proc/self/mem", "rb");
    if (mem_fd) {
        if (fseek(mem_fd, aligned_addr, SEEK_SET) == 0) {
            if (fread(mapped, 1, map_size, mem_fd) == map_size) {
                memcpy(buffer, (char*)mapped + offset, size);
                success = true;
            }
        }
        fclose(mem_fd);
    }
    
    munmap(mapped, map_size);
    return success;
}

// 万能读取函数 - 尝试所有方法
bool read_memory_ex(uint64_t addr, void* buffer, size_t size) {
    if (method1_direct_access(addr, buffer, size)) {
        return true;
    }
    
    if (method2_mapped_access(addr, buffer, size)) {
        return true;
    }
    
    // 尝试其他方法...
    return false;
}

// 读取指针
uint64_t read_pointer_ex(uint64_t addr) {
    uint64_t value = 0;
    if (read_memory_ex(addr, &value, sizeof(uint64_t))) {
        return clean_pointer(value);
    }
    return 0;
}

// 读取float
float read_float_ex(uint64_t addr) {
    float value = 0.0f;
    read_memory_ex(addr, &value, sizeof(float));
    return value;
}

// ============= 获取模块基址 =============

uint64_t get_module_base_ex(const char* module_name) {
    LOGD("查找模块基址: %s", module_name);
    
    char line[1024];
    FILE* fp = fopen("/proc/self/maps", "r");
    if (!fp) {
        LOGE("无法打开/proc/self/maps");
        return 0;
    }
    
    uint64_t base_addr = 0;
    bool found_module = false;
    
    while (fgets(line, sizeof(line), fp)) {
        // 查找.so文件
        if (strstr(line, module_name) && strstr(line, ".so")) {
            uint64_t start, end;
            if (sscanf(line, "%lx-%lx", &start, &end) == 2) {
                if (!found_module) {
                    base_addr = start;
                    found_module = true;
                    LOGD("✅ 找到模块 %s 基址: 0x%lx", module_name, base_addr);
                }
            }
        }
    }
    
    fclose(fp);
    
    if (!found_module) {
        LOGE("❌ 未找到模块: %s", module_name);
        
        // 重新读取maps并全部输出，方便调试
        fp = fopen("/proc/self/maps", "r");
        if (fp) {
            LOGD("当前内存映射:");
            while (fgets(line, sizeof(line), fp)) {
                if (strstr(line, ".so")) {
                    LOGD("  %s", line);
                }
            }
            fclose(fp);
        }
    }
    
    return base_addr;
}

// ============= 修正的指针链 =============
// libminecraftpe.so:bss[0]+86A20->1C8->230->0->2E0->1C

uint64_t resolve_pointer_chain_new(uint64_t base_addr) {
    LOGD("\n🎯 开始解析新指针链");
    LOGD("模块基址: 0x%lx", base_addr);
    
    if (base_addr == 0) {
        LOGE("❌ 基址为0");
        return 0;
    }
    
    uint64_t current_ptr = 0;
    
    // ===== 步骤1: bss[0] + 0x86A20 =====
    // 首先需要找到bss段的起始地址
    LOGD("步骤1: 查找bss段地址");
    
    uint64_t bss_addr = 0;
    FILE* fp = fopen("/proc/self/maps", "r");
    if (fp) {
        char line[256];
        while (fgets(line, sizeof(line), fp)) {
            if (strstr(line, "libminecraftpe.so") && strstr(line, "[anon:.bss]")) {
                if (sscanf(line, "%lx", &bss_addr) == 1) {
                    LOGD("✅ 找到.bss段地址: 0x%lx", bss_addr);
                    break;
                }
            }
        }
        fclose(fp);
    }
    
    if (bss_addr == 0) {
        // 如果找不到.bss，尝试使用基址
        LOGW("⚠️  未找到.bss段，使用基址");
        bss_addr = base_addr;
    }
    
    // 读取 bss[0] - 这是bss段的第一个元素
    uint64_t step1_addr = bss_addr + 0x86A20;
    LOGD("步骤1地址: 0x%lx (bss[0] + 0x86A20)", step1_addr);
    
    current_ptr = read_pointer_ex(step1_addr);
    if (current_ptr == 0) {
        LOGE("❌ 步骤1失败: 无法读取地址 0x%lx", step1_addr);
        return 0;
    }
    LOGD("✅ 步骤1成功: 指针值 = 0x%lx", current_ptr);
    
    // ===== 步骤2: + 0x1C8 =====
    uint64_t step2_addr = current_ptr + 0x1C8;
    LOGD("步骤2地址: 0x%lx (步骤1指针 + 0x1C8)", step2_addr);
    
    current_ptr = read_pointer_ex(step2_addr);
    if (current_ptr == 0) {
        LOGE("❌ 步骤2失败: 无法读取地址 0x%lx", step2_addr);
        return 0;
    }
    LOGD("✅ 步骤2成功: 指针值 = 0x%lx", current_ptr);
    
    // ===== 步骤3: + 0x230 =====
    uint64_t step3_addr = current_ptr + 0x230;
    LOGD("步骤3地址: 0x%lx (步骤2指针 + 0x230)", step3_addr);
    
    current_ptr = read_pointer_ex(step3_addr);
    if (current_ptr == 0) {
        LOGE("❌ 步骤3失败: 无法读取地址 0x%lx", step3_addr);
        return 0;
    }
    LOGD("✅ 步骤3成功: 指针值 = 0x%lx", current_ptr);
    
    // ===== 步骤4: + 0x0 (直接读取) =====
    uint64_t step4_addr = current_ptr + 0x0;
    LOGD("步骤4地址: 0x%lx (步骤3指针 + 0x0)", step4_addr);
    
    current_ptr = read_pointer_ex(step4_addr);
    if (current_ptr == 0) {
        LOGE("❌ 步骤4失败: 无法读取地址 0x%lx", step4_addr);
        return 0;
    }
    LOGD("✅ 步骤4成功: 指针值 = 0x%lx", current_ptr);
    
    // ===== 步骤5: + 0x2E0 =====
    uint64_t step5_addr = current_ptr + 0x2E0;
    LOGD("步骤5地址: 0x%lx (步骤4指针 + 0x2E0)", step5_addr);
    
    current_ptr = read_pointer_ex(step5_addr);
    if (current_ptr == 0) {
        LOGE("❌ 步骤5失败: 无法读取地址 0x%lx", step5_addr);
        return 0;
    }
    LOGD("✅ 步骤5成功: 指针值 = 0x%lx", current_ptr);
    
    // ===== 最终步骤: + 0x1C =====
    uint64_t final_addr = current_ptr + 0x1C;
    LOGD("🎯 最终地址: 0x%lx (步骤5指针 + 0x1C)", final_addr);
    
    return final_addr;
}

// ============= 备用方案：暴力搜索指针链 =============

uint64_t find_pointer_chain_bruteforce(uint64_t base_addr) {
    LOGD("\n🔍 尝试暴力搜索指针链");
    
    // 尝试搜索常见的内存结构
    const uint64_t start_addr = base_addr;
    const uint64_t end_addr = start_addr + 0x1000000; // 搜索16MB范围
    
    LOGD("搜索范围: 0x%lx - 0x%lx", start_addr, end_addr);
    
    for (uint64_t addr = start_addr; addr < end_addr; addr += 8) {
        // 读取潜在指针
        uint64_t ptr1 = read_pointer_ex(addr);
        if (ptr1 == 0 || ptr1 < 0x10000000000ULL) {
            continue;
        }
        
        // 检查可能的链式结构
        uint64_t ptr2_addr = ptr1 + 0x1C8;
        uint64_t ptr2 = read_pointer_ex(ptr2_addr);
        if (ptr2 == 0) continue;
        
        uint64_t ptr3_addr = ptr2 + 0x230;
        uint64_t ptr3 = read_pointer_ex(ptr3_addr);
        if (ptr3 == 0) continue;
        
        // 找到可能的链
        LOGD("🔍 发现潜在链结构:");
        LOGD("  基址偏移: 0x%lx", addr - base_addr);
        LOGD("  第一级指针: 0x%lx", ptr1);
        LOGD("  第二级指针: 0x%lx", ptr2);
        LOGD("  第三级指针: 0x%lx", ptr3);
        
        return addr;
    }
    
    return 0;
}

// ============= 主测试函数 =============

void test_pointer_chain_complete() {
    LOGD("\n🚀🚀🚀 开始完整指针链测试 🚀🚀🚀");
    
    // 1. 获取模块基址
    uint64_t base_addr = get_module_base_ex("libminecraftpe.so");
    if (base_addr == 0) {
        LOGE("❌ 无法获取模块基址");
        return;
    }
    
    LOGD("✅ 模块基址: 0x%lx", base_addr);
    
    // 2. 打印内存映射信息
    LOGD("\n📊 内存映射信息:");
    FILE* fp = fopen("/proc/self/maps", "r");
    if (fp) {
        char line[256];
        int count = 0;
        while (fgets(line, sizeof(line), fp) && count < 20) {
            if (strstr(line, "libminecraftpe.so")) {
                LOGD("  %s", line);
                count++;
            }
        }
        fclose(fp);
    }
    
    // 3. 解析指针链
    LOGD("\n🔗 解析指针链...");
    uint64_t target_addr = resolve_pointer_chain_new(base_addr);
    
    if (target_addr == 0) {
        LOGW("⚠️  标准指针链失败，尝试备用方案...");
        
        // 备用方案1：尝试暴力搜索
        uint64_t chain_start = find_pointer_chain_bruteforce(base_addr);
        if (chain_start != 0) {
            LOGD("备用方案找到链起点: 0x%lx", chain_start);
            target_addr = resolve_pointer_chain_new(chain_start);
        }
    }
    
    if (target_addr == 0) {
        LOGE("❌ 所有指针链解析方法都失败");
        return;
    }
    
    LOGD("✅ 目标地址: 0x%lx", target_addr);
    
    // 4. 读取当前值
    float current_value = read_float_ex(target_addr);
    LOGD("📖 当前float值: %f", current_value);
    LOGD("📖 十六进制: 0x%08x", *(uint32_t*)&current_value);
    
    // 5. 测试写入
    if (target_addr != 0) {
        LOGD("\n🧪 测试写入操作:");
        
        // 备份原值
        float original_value = current_value;
        
        // 测试写入0
        float* ptr = reinterpret_cast<float*>(target_addr);
        *ptr = 0.0f;
        
        // 验证
        float verify_value = *ptr;
        if (verify_value == 0.0f) {
            LOGD("✅ 写入0测试成功");
        } else {
            LOGD("❌ 写入0测试失败: %f", verify_value);
        }
        
        // 恢复原值
        *ptr = original_value;
        LOGD("🔄 恢复原值: %f", *ptr);
        
        // 测试写入特定值
        float test_value = 999.0f;
        *ptr = test_value;
        float new_value = *ptr;
        LOGD("写入 %f -> 读取 %f (期望 %f)", test_value, new_value, test_value);
        
        // 恢复
        *ptr = original_value;
    }
    
    LOGD("\n🎉 测试完成!");
}

// ============= JNI导出函数 =============

extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TestUi_startnati(JNIEnv *env, jobject thiz) {
    LOGD("\n📱 JNI调用: testPointerChainNew");
    test_pointer_chain_complete();
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_example_xposedfloatingwindow_TestUi_getModuleBaseEx(JNIEnv *env, jobject thiz, jstring module_name) {
    const char* name = env->GetStringUTFChars(module_name, nullptr);
    uint64_t base = get_module_base_ex(name);
    env->ReleaseStringUTFChars(module_name, name);
    
    return (jlong)base;
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_example_xposedfloatingwindow_TestUi_resolveNewPointerChain(JNIEnv *env, jobject thiz, jlong base_addr) {
    return (jlong)resolve_pointer_chain_new((uint64_t)base_addr);
}

extern "C" JNIEXPORT jfloat JNICALL
Java_com_example_xposedfloatingwindow_TestUi_readFloatEx(JNIEnv *env, jobject thiz, jlong address) {
    return read_float_ex((uint64_t)address);
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TestUi_writeFloatEx(JNIEnv *env, jobject thiz, jlong address, jfloat value) {
    float* ptr = reinterpret_cast<float*>((uint64_t)address);
    float original = *ptr;
    *ptr = value;
    LOGD("写入: %f -> %f", original, *ptr);
}

// 测试所有方法
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TestUi_runCompleteTestEx(JNIEnv *env, jobject thiz) {
    LOGD("\n========== 完整测试 (新指针链) ==========");
    test_pointer_chain_complete();
}