#ifndef TEST_HOOK_H
#define TEST_HOOK_H

#include <jni.h>
#include <android/log.h>
#include <unistd.h>

#define LOG_TAG "hook"
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

// Hook函数指针定义
typedef void (*NativeKeyHandler_t)(JNIEnv* env, jobject obj, jint keyCode, jboolean isDown);
extern NativeKeyHandler_t original_nativeKeyHandler;

// Hook函数声明
void hooked_nativeKeyHandler(JNIEnv* env, jobject obj, jint keyCode, jboolean isDown);

// Hook初始化函数
void init_hook();

#endif // TEST_HOOK_H