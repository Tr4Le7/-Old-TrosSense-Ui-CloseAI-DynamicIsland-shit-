#include <jni.h>
#include <android/log.h>
#include <cstdint>
#include <cstring>
#include <vector>
#include <atomic>
#include <thread>
#include <chrono>
#include <map>
#include "PointChainer.h"

#define LOG_TAG "IsBlock"
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

// 模块名，根据你的游戏版本可能需要调整
const char* MODULE_NAME = "libminecraftpe.so";

// 指针链结构体
struct PointerChain {
    const char* name;
    uint64_t bss_offset;
    std::vector<uint64_t> offsets;
    uint64_t final_address; // 存储解析后的最终地址
    bool resolved;          // 是否已解析成功
};

// 第一条指针链：bss+23830->660->38->598->E8->2F0 (用于检测的DWORD值)
PointerChain detection_chain = {
    "检测链",
    0x23830,
    {0x660, 0x38, 0x598, 0xE8, 0x2F0},
    0,
    false
};

// 第二条指针链：bss+23830->660->38->598->E8->2F6 (用于读取byte值的链)
PointerChain byte_chain = {
    "方块数量链",
    0x23830,
    {0x660, 0x38, 0x598, 0xE8, 0x2F6},
    0,
    false
};

// 全局控制变量
static std::atomic<bool> g_is_monitoring(false);
static std::atomic<bool> g_stop_monitoring(false);
static std::atomic<uint32_t> g_detection_count(0);
static std::thread g_monitor_thread;

// 解析指针链函数
bool resolve_pointer_chain(PointChainer& chainer, PointerChain& chain) {
    uint64_t bss_base = chainer.get_bss_base();
    if (bss_base == 0) {
        LOGE("[%s] 获取BSS基址失败", chain.name);
        return false;
    }
    
    LOGD("[%s] BSS基址: 0x%lx", chain.name, bss_base);
    
    // 起始地址 = BSS基址 + 偏移
    uint64_t current_address = bss_base + chain.bss_offset;
    LOGD("[%s] 起始地址 (BSS+0x%lx): 0x%lx", chain.name, chain.bss_offset, current_address);
    
    // 遍历指针链
    for (size_t i = 0; i < chain.offsets.size(); ++i) {
        // 读取指针
        uint64_t next_ptr = chainer.read_ptr(current_address);
        if (!PointChainer::is_valid_address(next_ptr)) {
            LOGE("[%s] 第 %zu 级指针无效 (地址: 0x%lx)", chain.name, i + 1, current_address);
            return false;
        }
        
        LOGD("[%s] 第 %zu 级: 0x%lx -> 指向 0x%lx", chain.name, i + 1, current_address, next_ptr);
        
        // 计算下一级地址
        current_address = next_ptr + chain.offsets[i];
        LOGD("[%s] 第 %zu 级偏移 +0x%lx: 0x%lx", chain.name, i + 1, chain.offsets[i], current_address);
    }
    
    chain.final_address = current_address;
    chain.resolved = true;
    
    LOGD("[%s] 解析完成，最终地址: 0x%lx", chain.name, chain.final_address);
    
    return true;
}

// 读取byte值（8位无符号整数）
uint8_t read_byte(uint64_t address) {
    if (!PointChainer::is_valid_address(address)) {
        LOGE("读取byte值失败，地址无效: 0x%lx", address);
        return 0;
    }
    
    uint8_t value = 0;
    memcpy(&value, reinterpret_cast<void*>(address), sizeof(uint8_t));
    
    return value;
}

// 读取最终地址的DWORD值（32位无符号整数）
uint32_t read_dword_from_chain(PointerChain& chain) {
    if (!chain.resolved || chain.final_address == 0) {
        LOGE("[%s] 指针链未解析或无效", chain.name);
        return 0;
    }
    
    LOGD("[%s] 读取DWORD，地址: 0x%lx", chain.name, chain.final_address);
    
    // 使用PointChainer读取32位无符号整数
    PointChainer chainer(MODULE_NAME);
    uint32_t value = chainer.read_uint32(chain.final_address);
    
    LOGD("[%s] DWORD值: 0x%08x (%u)", chain.name, value, value);
    
    return value;
}

// 初始化并解析两条指针链
bool init_chains() {
    LOGI("初始化指针链...");
    
    PointChainer chainer(MODULE_NAME);
    
    // 解析第一条链（检测链）
    LOGI("解析第一条指针链（检测链）...");
    if (!resolve_pointer_chain(chainer, detection_chain)) {
        LOGE("第一条指针链解析失败");
        return false;
    }
    
    // 解析第二条链（方块数量链）
    LOGI("解析第二条指针链（方块数量链）...");
    if (!resolve_pointer_chain(chainer, byte_chain)) {
        LOGE("第二条指针链解析失败");
        // 注意：即使第二条链失败，我们仍然可以继续使用第一条链
    }
    
    LOGI("指针链初始化完成");
    LOGI("检测链地址: 0x%lx", detection_chain.final_address);
    LOGI("方块数量链地址: 0x%lx", byte_chain.final_address);
    
    return detection_chain.resolved; // 至少检测链要成功
}

// 监控线程函数 - 修改为50ms检测间隔
void monitor_thread_func() {
    LOGI("开始监控线程，检测间隔: 50ms");
    
    // 初始化指针链
    if (!init_chains()) {
        LOGE("指针链初始化失败，监控停止");
        g_is_monitoring.store(false);
        return;
    }
    
    while (!g_stop_monitoring.load()) {
        try {
            // 读取检测链的DWORD值
            uint32_t current_detection_value = read_dword_from_chain(detection_chain);
            g_detection_count++;
            
            // 检查检测值是否不等于0
            if (current_detection_value != 0) {
                // 如果第二条链解析成功，则读取方块数量
                if (byte_chain.resolved && byte_chain.final_address != 0) {
                    uint8_t block_count = read_byte(byte_chain.final_address);
                    
                    LOGD("📊 检测到方块! 计数:%u 数量:%d", 
                         g_detection_count.load(), block_count);
                } else {
                    LOGD("✅ 检测到非零值: 计数:%u 值:0x%08x(%u)", 
                         g_detection_count.load(), current_detection_value, current_detection_value);
                }
            }
            
            // 定期输出统计信息
            if (g_detection_count.load() % 200 == 0) { // 每200次检测输出一次（约10秒）
                LOGI("监控统计: 已检测 %u 次", g_detection_count.load());
            }
            
            // 延迟50ms后再次检测
            std::this_thread::sleep_for(std::chrono::milliseconds(5));
            
        } catch (const std::exception& e) {
            LOGE("监控线程异常: %s", e.what());
            std::this_thread::sleep_for(std::chrono::seconds(1));
        } catch (...) {
            LOGE("监控线程未知异常");
            std::this_thread::sleep_for(std::chrono::seconds(1));
        }
    }
    
    LOGI("监控线程结束，总检测次数: %u", g_detection_count.load());
}

// =========================== JNI 方法 ===========================

// JNI方法 - 检测是否是方块（返回布尔值）
extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_xposedfloatingwindow_BlockCount_IsBlock(JNIEnv* env, jclass clazz) {
    LOGD("调用 IsBlock() 方法...");
    
    if (!detection_chain.resolved) {
        LOGI("检测链未解析，正在初始化...");
        if (!init_chains()) {
            LOGE("指针链初始化失败");
            return JNI_FALSE;
        }
    }
    
    g_detection_count++;
    uint32_t detection_value = read_dword_from_chain(detection_chain);
    
    if (detection_value != 0) {
        LOGD("IsBlock[%u]: 检测到方块 (值: 0x%08x)", 
             g_detection_count.load(), detection_value);
        return JNI_TRUE;
    } else {
        LOGD("IsBlock[%u]: 未检测到方块 (值: 0)", 
             g_detection_count.load());
        return JNI_FALSE;
    }
}

// JNI方法 - 获取方块数量（BlockNum）
extern "C" JNIEXPORT jint JNICALL
Java_com_example_xposedfloatingwindow_BlockCount_BlockNum(JNIEnv* env, jclass clazz) {
    LOGD("调用 BlockNum() 方法...");
    
    if (!byte_chain.resolved || byte_chain.final_address == 0) {
        LOGI("方块数量链未解析，正在初始化...");
        if (!init_chains()) {
            LOGE("指针链初始化失败");
            return 0;
        }
    }
    
    if (!byte_chain.resolved) {
        LOGE("方块数量链解析失败，无法读取方块数量");
        return 0;
    }
    
    uint8_t block_count = read_byte(byte_chain.final_address);
    
    LOGD("BlockNum[%u]: 方块数量: %d (0x%02x)", 
         g_detection_count.load(), block_count, block_count);
    
    return (jint)block_count;
}

// JNI方法 - 初始化指针链
extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_xposedfloatingwindow_BlockCount_initChains(JNIEnv* env, jclass clazz) {
    LOGD("调用 initChains() 方法...");
    return init_chains() ? JNI_TRUE : JNI_FALSE;
}

// JNI方法 - 开始持续监控（50ms检测间隔）
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_BlockCount_startMonitoring(JNIEnv* env, jclass clazz) {
    if (g_is_monitoring.load()) {
        LOGI("监控已经在运行");
        return;
    }
    
    LOGI("开始持续监控...");
    LOGI("模块: %s", MODULE_NAME);
    LOGI("检测间隔: 50ms");
    LOGI("检测链: BSS+0x%lx->660->38->598->E8->2F0", detection_chain.bss_offset);
    LOGI("方块数量链: BSS+0x%lx->660->38->598->E8->2F6", byte_chain.bss_offset);
    
    // 重置状态
    g_stop_monitoring.store(false);
    g_is_monitoring.store(true);
    g_detection_count.store(0);
    
    // 启动监控线程
    g_monitor_thread = std::thread(monitor_thread_func);
    
    LOGI("监控线程已启动");
}

// JNI方法 - 停止持续监控
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_BlockCount_stopMonitoring(JNIEnv* env, jclass clazz) {
    if (!g_is_monitoring.load()) {
        LOGI("监控没有在运行");
        return;
    }
    
    LOGI("停止持续监控...");
    
    g_stop_monitoring.store(true);
    
    if (g_monitor_thread.joinable()) {
        g_monitor_thread.join();
    }
    
    g_is_monitoring.store(false);
    
    LOGI("监控已停止，总检测次数: %u", g_detection_count.load());
}

// JNI方法 - 检查监控状态
extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_xposedfloatingwindow_BlockCount_isMonitoring(JNIEnv* env, jclass clazz) {
    return g_is_monitoring.load() ? JNI_TRUE : JNI_FALSE;
}

// JNI方法 - 获取检测次数统计
extern "C" JNIEXPORT jint JNICALL
Java_com_example_xposedfloatingwindow_BlockCount_getDetectionCount(JNIEnv* env, jclass clazz) {
    return (jint)g_detection_count.load();
}