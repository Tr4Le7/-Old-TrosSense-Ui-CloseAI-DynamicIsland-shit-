#include "TestHook.h"
#include "And64InlineHook.hpp"
#include <dlfcn.h>
#include <cstdlib>
#include <unistd.h>
#include <cinttypes>
#include <sys/mman.h>
#include <sys/syscall.h>
#include <stdio.h>
#include <string.h>
#include <fcntl.h>
#include <malloc.h>
#include <time.h>  // 添加time.h头文件

// 全局变量
NativeKeyHandler_t original_nativeKeyHandler = nullptr;
uintptr_t libminecraftpe_base = 0;
uintptr_t nativeKeyHandler_addr = 0xC863A30;

// 获取线程ID
static inline pid_t get_tid() {
    return syscall(__NR_gettid);
}

// PE版本按键映射（可能主要是虚拟按键）
const char* get_key_name(jint keyCode) {
    // Android标准按键
    switch(keyCode) {
        case 4: return "KEYCODE_BACK";
        case 19: return "KEYCODE_DPAD_UP";
        case 20: return "KEYCODE_DPAD_DOWN";
        case 21: return "KEYCODE_DPAD_LEFT";
        case 22: return "KEYCODE_DPAD_RIGHT";
        case 23: return "KEYCODE_DPAD_CENTER";
        case 24: return "KEYCODE_VOLUME_UP";
        case 25: return "KEYCODE_VOLUME_DOWN";
        case 62: return "KEYCODE_SPACE";
        case 66: return "KEYCODE_ENTER";
        case 67: return "KEYCODE_DEL";
        case 82: return "KEYCODE_MENU";
        case 84: return "KEYCODE_SEARCH";
        case 85: return "KEYCODE_MEDIA_PLAY_PAUSE";
        case 86: return "KEYCODE_MEDIA_STOP";
        case 87: return "KEYCODE_MEDIA_NEXT";
        case 88: return "KEYCODE_MEDIA_PREVIOUS";
        case 89: return "KEYCODE_MEDIA_REWIND";
        case 90: return "KEYCODE_MEDIA_FAST_FORWARD";
        case 91: return "KEYCODE_MUTE";
        case 99: return "KEYCODE_BUTTON_A";
        case 100: return "KEYCODE_BUTTON_B";
        case 101: return "KEYCODE_BUTTON_C";
        case 102: return "KEYCODE_BUTTON_X";
        case 103: return "KEYCODE_BUTTON_Y";
        case 104: return "KEYCODE_BUTTON_Z";
        case 105: return "KEYCODE_BUTTON_L1";
        case 106: return "KEYCODE_BUTTON_R1";
        case 107: return "KEYCODE_BUTTON_L2";
        case 108: return "KEYCODE_BUTTON_R2";
        case 109: return "KEYCODE_BUTTON_THUMBL";
        case 110: return "KEYCODE_BUTTON_THUMBR";
        case 111: return "KEYCODE_ESCAPE";
        case 112: return "KEYCODE_FORWARD_DEL";
        case 113: return "KEYCODE_CTRL_LEFT";
        case 114: return "KEYCODE_CTRL_RIGHT";
        case 115: return "KEYCODE_CAPS_LOCK";
        case 116: return "KEYCODE_SCROLL_LOCK";
        case 121: return "KEYCODE_MOVE_HOME";
        case 122: return "KEYCODE_MOVE_END";
        case 123: return "KEYCODE_INSERT";
        case 124: return "KEYCODE_FORWARD";
        case 131: return "KEYCODE_CUT";
        case 132: return "KEYCODE_COPY";
        case 133: return "KEYCODE_PASTE";
        default: 
            // 检查是否是游戏手柄按键
            if (keyCode >= 96 && keyCode <= 110) {
                return "游戏手柄按键";
            }
            // 检查是否是系统按键
            if (keyCode >= 1 && keyCode <= 83) {
                return "系统按键";
            }
            return "未知按键";
    }
}

// Hook函数实现（先假设4个参数）
void hooked_nativeKeyHandler(JNIEnv* env, jobject obj, jint keyCode, jboolean isDown) {
    LOGD("========== nativeKeyHandler 钩子触发 [PE] ==========");
    
    // 记录时间戳
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    LOGD("时间: %ld秒", ts.tv_sec);
    
    LOGD("线程: %ld", (long)get_tid());
    LOGD("按键代码: %d (%s)", keyCode, get_key_name(keyCode));
    LOGD("按下状态: %s", isDown ? "按下" : "释放");
    
    // 尝试获取更多信息
    if (env && obj) {
        // 获取类名
        jclass objClass = env->GetObjectClass(obj);
        if (objClass) {
            jmethodID getName = env->GetMethodID(objClass, "getClass", "()Ljava/lang/Class;");
            if (getName) {
                jclass clsClass = env->FindClass("java/lang/Class");
                if (clsClass) {
                    jmethodID getSimpleName = env->GetMethodID(clsClass, "getSimpleName", "()Ljava/lang/String;");
                    if (getSimpleName) {
                        jobject clsObj = env->CallObjectMethod(objClass, getName);
                        if (clsObj) {
                            jstring nameStr = (jstring)env->CallObjectMethod(clsObj, getSimpleName);
                            if (nameStr) {
                                const char* className = env->GetStringUTFChars(nameStr, nullptr);
                                LOGD("调用类: %s", className);
                                env->ReleaseStringUTFChars(nameStr, className);
                            }
                            env->DeleteLocalRef(nameStr);
                        }
                        env->DeleteLocalRef(clsObj);
                    }
                    env->DeleteLocalRef(clsClass);
                }
            }
            env->DeleteLocalRef(objClass);
        }
    }
    
    // 记录到文件（可选，用于长期分析）
    FILE* logFile = fopen("/sdcard/minecraft_keylog.txt", "a");
    if (logFile) {
        fprintf(logFile, "%ld %d %d\n", ts.tv_sec, keyCode, isDown);
        fclose(logFile);
    }
    
    // 调用原始函数
    if (original_nativeKeyHandler) {
        LOGD("调用原始函数...");
        original_nativeKeyHandler(env, obj, keyCode, isDown);
    } else {
        LOGE("原始函数指针为空!");
    }
    
    LOGD("========== 钩子结束 ==========\n");
}

// 获取模块基址
uintptr_t get_module_base(const char* module_name) {
    FILE* fp = fopen("/proc/self/maps", "r");
    if (!fp) {
        LOGE("无法打开/proc/self/maps");
        return 0;
    }
    
    char line[512];
    uintptr_t base_addr = 0;
    
    while (fgets(line, sizeof(line), fp)) {
        if (strstr(line, module_name)) {
            char* dash = strchr(line, '-');
            if (dash) {
                *dash = '\0';
                base_addr = strtoull(line, nullptr, 16);
                break;
            }
        }
    }
    
    fclose(fp);
    return base_addr;
}

// 分析函数参数数量
int analyze_parameter_count(void* func_addr) {
    LOGD("分析函数参数...");
    
    // 读取函数前几条指令
    uint32_t* code = (uint32_t*)func_addr;
    
    // ARM64参数传递规则：
    // X0: JNIEnv*
    // X1: jobject/jclass
    // X2-X7: 额外参数
    // 更多参数使用栈传递
    
    // 查找对X2-X7寄存器的使用
    int param_count = 2; // 至少2个参数（JNIEnv*, jobject）
    
    for (int i = 0; i < 20; i++) {
        uint32_t insn = code[i];
        
        // 检查是否使用X2-X7作为源寄存器
        uint32_t rn = (insn >> 5) & 0x1F; // 源寄存器
        if (rn >= 2 && rn <= 7) {
            LOGD("指令[%d] 使用X%d寄存器", i, rn);
            if (rn > param_count) {
                param_count = rn;
            }
        }
        
        // 检查是否从栈加载参数
        if ((insn & 0xFFC00000) == 0xF9400000) { // LDR Xt, [Xn, #imm]
            uint32_t rn = (insn >> 5) & 0x1F;
            if (rn == 31) { // X31是栈指针SP
                LOGD("指令[%d] 从栈加载参数", i);
                param_count = 8; // 可能超过7个参数
            }
        }
    }
    
    LOGD("推测参数数量: %d (包含JNIEnv*和jobject)", param_count);
    return param_count;
}

// 初始化Hook
void init_hook() {
    LOGD("开始初始化钩子...");
    
    // 获取libminecraftpe.so基址
    libminecraftpe_base = get_module_base("libminecraftpe.so");
    if (!libminecraftpe_base) {
        LOGE("获取libminecraftpe.so基址失败!");
        return;
    }
    
    LOGD("libminecraftpe.so基址: 0x%lx", libminecraftpe_base);
    
    // 计算绝对地址
    uintptr_t target_addr = libminecraftpe_base + nativeKeyHandler_addr;
    void* target_func = reinterpret_cast<void*>(target_addr);
    
    LOGD("目标函数地址: %p", target_func);
    
    // 解析函数信息
    Dl_info info;
    if (dladdr(target_func, &info)) {
        LOGD("函数所在库: %s", info.dli_fname);
        LOGD("函数符号: %s", info.dli_sname ? info.dli_sname : "(无符号)");
        LOGD("函数偏移: 0x%lx", (uintptr_t)target_func - (uintptr_t)info.dli_fbase);
    }
    
    // 分析函数参数数量
    int param_count = analyze_parameter_count(target_func);
    LOGD("nativeKeyHandler可能有 %d 个参数", param_count - 2); // 减去JNIEnv*和jobject
    
    // 安装Hook
    LOGD("开始安装钩子...");
    void* trampoline = nullptr;
    
    A64HookFunction(target_func, (void*)hooked_nativeKeyHandler, &trampoline);
    
    if (trampoline) {
        original_nativeKeyHandler = reinterpret_cast<NativeKeyHandler_t>(trampoline);
        LOGD("钩子安装成功!");
        LOGD("蹦床地址: %p", trampoline);
        
        // 验证蹦床
        LOGD("验证蹦床功能...");
        
        // 测试调用（仅测试）
        LOGD("钩子准备就绪，等待按键事件...");
        
    } else {
        LOGE("钩子安装失败!");
    }
}

// JNI入口函数
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TestUi_starthook(JNIEnv* env, jobject thiz) {
    LOGD("JNI starthook被调用!");
    
    // 获取当前包名（确认是Minecraft）
    jclass activityClass = env->FindClass("android/app/Activity");
    if (activityClass) {
        jmethodID getPackageName = env->GetMethodID(activityClass, "getPackageName", "()Ljava/lang/String;");
        if (getPackageName) {
            jstring packageName = (jstring)env->CallObjectMethod(thiz, getPackageName);
            if (packageName) {
                const char* pkg = env->GetStringUTFChars(packageName, nullptr);
                LOGD("当前包名: %s", pkg);
                env->ReleaseStringUTFChars(packageName, pkg);
            }
        }
    }
    
    init_hook();
}

// 自动启动
__attribute__((constructor)) void init_on_load() {
    LOGD("======================================");
    LOGD("Minecraft PE 按键钩子加载");
    LOGD("进程ID: %d", getpid());
    LOGD("======================================");
    
    // 延迟2秒启动
    sleep(2);
    init_hook();
}