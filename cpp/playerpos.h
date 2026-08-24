#ifndef PLAYER_POS_H
#define PLAYER_POS_H

#include <cstdint>
#include <atomic>
#include <mutex>

// 最大玩家数量
constexpr int MAX_PLAYERS = 30;

// 玩家坐标结构
struct PlayerPosition {
    uint64_t base_address;   // 玩家基地址
    float x;                 // X坐标
    float y;                 // Y坐标
    float z;                 // Z坐标
    float collision_x;       // X碰撞箱
    bool valid;              // 数据是否有效
    int player_index;        // 玩家索引
    bool is_self;            // 是否是自己的角色
    uint64_t last_update;    // 最后更新时间戳
};

// 全局变量声明
extern std::atomic<bool> g_running;
extern PlayerPosition g_player_positions[MAX_PLAYERS];
extern std::mutex g_position_mutex;

// 函数声明
void start_continuous_monitor();
void stop_continuous_monitor();
bool update_all_player_positions();
bool get_player_position(int player_index, PlayerPosition& position);

#endif // PLAYER_POS_H