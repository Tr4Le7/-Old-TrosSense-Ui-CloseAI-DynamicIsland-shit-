#ifndef MODEL_MATRIX_H
#define MODEL_MATRIX_H

#include <cstdint>
#include <vector>
#include <atomic>
#include <mutex>
#include <jni.h>

// 矩阵信息结构
struct MatrixInfo {
    uint64_t base_address;          // 矩阵基地址（Dword所在地址）
    uint64_t x_address;            // X坐标地址
    float x_value;                 // X坐标值
    uint32_t dword_value;          // 特征Dword值
    float float_one_value;         // 偏移0x4的float值
    float matrix_values[16];       // 完整的4x4矩阵
};

// 全局变量声明
extern std::atomic<bool> g_matrix_search_running;
extern pthread_t g_matrix_thread_id;
extern std::vector<MatrixInfo> g_found_matrices;
extern std::mutex g_matrix_mutex;

// 函数声明
void start_model_matrix_search();
void stop_model_matrix_search();
std::vector<uint64_t> search_all_dword_addresses();

// JNI函数声明
#ifdef __cplusplus
extern "C" {
#endif

JNIEXPORT void JNICALL Java_com_example_xposedfloatingwindow_TestUi_startnative10(JNIEnv* env, jobject thiz);
JNIEXPORT void JNICALL Java_com_example_xposedfloatingwindow_TestUi_stopnative10(JNIEnv* env, jobject thiz);

#ifdef __cplusplus
}
#endif

#endif // MODEL_MATRIX_H