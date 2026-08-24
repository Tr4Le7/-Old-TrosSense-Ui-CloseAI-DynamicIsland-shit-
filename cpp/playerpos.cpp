#include "playerpos.h"
#include "PointChainer.h"

#include <unistd.h>
#include <cstdio>
#include <cstring>
#include <android/log.h>
#include <jni.h>
#include <pthread.h>
#include <atomic>
#include <mutex>
#include <ctime>

#define LOG_TAG "PlayerPosReader"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

// 全局变量定义
std::atomic<bool> g_running(false);
pthread_t g_thread_id;
PlayerPosition g_player_positions[MAX_PLAYERS];
std::mutex g_position_mutex;
static const int MONITOR_INTERVAL_MS = 500; // 监控间隔500ms

// 指针链：libminecraftpe.so:bss[0]+86A20->1C8->230->0x10*i->2E8
// i=0: 自己的角色 (selfpos)
// i>0: 其他玩家 (playerpos)
uint64_t traverse_player_chain(PointChainer& chainer, int player_index) {
    // 获取BSS基址
    uint64_t bss_base = chainer.get_bss_base();
    if (!PointChainer::is_valid_address(bss_base)) {
        return 0;
    }
    
    // 第一级: bss[0] + 0x86A20
    uint64_t step1_addr = bss_base + 0x86A20;
    uint64_t value1 = chainer.read_ptr(step1_addr);
    if (!PointChainer::is_valid_address(value1)) {
        return 0;
    }
    
    // 第二级: + 0x1C8
    uint64_t step2_addr = value1 + 0x1C8;
    uint64_t value2 = chainer.read_ptr(step2_addr);
    if (!PointChainer::is_valid_address(value2)) {
        return 0;
    }
    
    // 第三级: + 0x230
    uint64_t step3_addr = value2 + 0x230;
    uint64_t value3 = chainer.read_ptr(step3_addr);
    if (!PointChainer::is_valid_address(value3)) {
        return 0;
    }
    
    // 第四级: + 0x10 * player_index (每个玩家偏移0x10)
    uint64_t step4_addr = value3 + (0x10 * player_index);
    uint64_t value4 = chainer.read_ptr(step4_addr);
    if (!PointChainer::is_valid_address(value4)) {
        return 0;
    }
    
    // 第五级: + 0x2E8 (玩家对象基址)
    uint64_t step5_addr = value4 + 0x2E8;
    uint64_t player_base = chainer.read_ptr(step5_addr);
    if (!PointChainer::is_valid_address(player_base)) {
        return 0;
    }
    
    return player_base;
}

// 读取玩家坐标信息
bool read_player_position(PointChainer& chainer, uint64_t player_base, PlayerPosition& position) {
    if (!PointChainer::is_valid_address(player_base)) {
        return false;
    }
    
    // 读取坐标
    position.x = chainer.read_float(player_base + 0x0);      // X坐标
    position.y = chainer.read_float(player_base + 0x4);      // Y坐标
    position.z = chainer.read_float(player_base + 0x8);      // Z坐标
    position.collision_x = chainer.read_float(player_base + 0x18); // X碰撞箱
    
    // 验证坐标有效性（简单范围检查）
    const float MIN_COORD = -1000000.0f;
    const float MAX_COORD = 1000000.0f;
    
    bool coords_valid = 
        (position.x >= MIN_COORD && position.x <= MAX_COORD) &&
        (position.y >= MIN_COORD && position.y <= MAX_COORD) &&
        (position.z >= MIN_COORD && position.z <= MAX_COORD);
    
    return coords_valid;
}

// 更新所有玩家的坐标信息
bool update_all_player_positions() {
    std::lock_guard<std::mutex> lock(g_position_mutex);
    
    // 创建PointChainer实例
    static PointChainer chainer("libminecraftpe.so");
    
    int valid_count = 0;
    
    for (int i = 0; i < MAX_PLAYERS; i++) {
        // 获取玩家基址
        uint64_t player_base = traverse_player_chain(chainer, i);
        
        if (!PointChainer::is_valid_address(player_base)) {
            g_player_positions[i].valid = false;
            continue;
        }
        
        // 读取坐标
        PlayerPosition pos;
        pos.base_address = player_base;
        pos.player_index = i;
        pos.is_self = (i == 0); // i=0是自己的角色
        
        if (read_player_position(chainer, player_base, pos)) {
            pos.valid = true;
            pos.last_update = static_cast<uint64_t>(time(nullptr));
            
            g_player_positions[i] = pos;
            valid_count++;
        } else {
            g_player_positions[i].valid = false;
        }
    }
    
    return (valid_count > 0);
}

// 获取玩家坐标
bool get_player_position(int player_index, PlayerPosition& position) {
    if (player_index < 0 || player_index >= MAX_PLAYERS) {
        return false;
    }
    
    std::lock_guard<std::mutex> lock(g_position_mutex);
    
    if (!g_player_positions[player_index].valid) {
        return false;
    }
    
    position = g_player_positions[player_index];
    return true;
}

// 持续监控线程函数
void* continuous_monitor_thread(void* arg) {
    while (g_running) {
        update_all_player_positions();
        usleep(MONITOR_INTERVAL_MS * 1000);
    }
    return NULL;
}

// 启动持续监控
void start_continuous_monitor() {
    if (g_running) {
        return;
    }
    
    // 初始化玩家坐标数组
    for (int i = 0; i < MAX_PLAYERS; i++) {
        g_player_positions[i].base_address = 0;
        g_player_positions[i].x = 0.0f;
        g_player_positions[i].y = 0.0f;
        g_player_positions[i].z = 0.0f;
        g_player_positions[i].collision_x = 0.0f;
        g_player_positions[i].valid = false;
        g_player_positions[i].player_index = i;
        g_player_positions[i].is_self = (i == 0);
        g_player_positions[i].last_update = 0;
    }
    
    g_running = true;
    
    // 创建监控线程
    int ret = pthread_create(&g_thread_id, NULL, continuous_monitor_thread, NULL);
    if (ret != 0) {
        g_running = false;
        return;
    }
    
    // 设置线程名称
    pthread_setname_np(g_thread_id, "PosMonitorThread");
}

// 停止持续监控
void stop_continuous_monitor() {
    if (!g_running) {
        return;
    }
    
    g_running = false;
    pthread_join(g_thread_id, NULL);
}