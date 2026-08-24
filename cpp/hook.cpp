#include <jni.h>
#include <android/log.h>
#include <dlfcn.h>
#include <EGL/egl.h>
#include <GLES2/gl2.h>
#include <GLES2/gl2ext.h>
#include <cmath>
#include <string>
#include <unistd.h>
#include "And64InlineHook.hpp"

#define LOG_TAG "MCPE_Hook"
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif

// Minecraft PE版本特定的函数签名
static void* (*original_mce_render_frame)(void* render_system, void* render_info) = nullptr;
static void* (*original_mce_draw_jobs)(void* render_system, void* render_info) = nullptr;
static void (*original_minecraft_render)(void* renderer) = nullptr;

// OpenGL状态变量
static bool g_initialized = false;
static bool g_hook_initialized = false;
static bool g_drawing = false;
static bool g_hook_success = false;

// OpenGL资源
static GLuint g_program = 0;
static GLuint g_vertex_buffer = 0;
static GLuint g_index_buffer = 0;
static GLint g_position_attrib = -1;

// 延迟绘制机制
static int g_frame_count = 0;
static const int DRAW_INTERVAL = 5;

// 顶点着色器源码
static const char* VERTEX_SHADER = 
    "attribute vec4 vPosition;\n"
    "void main() {\n"
    "    gl_Position = vPosition;\n"
    "}\n";

// 片段着色器源码
static const char* FRAGMENT_SHADER = 
    "precision mediump float;\n"
    "void main() {\n"
    "    gl_FragColor = vec4(1.0, 0.0, 0.0, 0.7);\n"
    "}\n";

// 编译着色器
static GLuint compileShader(GLenum type, const char* source) {
    GLuint shader = glCreateShader(type);
    glShaderSource(shader, 1, &source, NULL);
    glCompileShader(shader);
    
    GLint compiled;
    glGetShaderiv(shader, GL_COMPILE_STATUS, &compiled);
    if (!compiled) {
        GLint infoLen = 0;
        glGetShaderiv(shader, GL_INFO_LOG_LENGTH, &infoLen);
        if (infoLen > 1) {
            char* infoLog = (char*)malloc(infoLen);
            glGetShaderInfoLog(shader, infoLen, NULL, infoLog);
            LOGE("着色器编译错误: %s", infoLog);
            free(infoLog);
        }
        glDeleteShader(shader);
        return 0;
    }
    return shader;
}

// 创建着色器程序
static GLuint createProgram() {
    GLuint vertexShader = compileShader(GL_VERTEX_SHADER, VERTEX_SHADER);
    if (!vertexShader) {
        LOGE("顶点着色器编译失败");
        return 0;
    }
    
    GLuint fragmentShader = compileShader(GL_FRAGMENT_SHADER, FRAGMENT_SHADER);
    if (!fragmentShader) {
        glDeleteShader(vertexShader);
        LOGE("片段着色器编译失败");
        return 0;
    }
    
    GLuint program = glCreateProgram();
    if (!program) {
        LOGE("创建程序失败");
        glDeleteShader(vertexShader);
        glDeleteShader(fragmentShader);
        return 0;
    }
    
    glAttachShader(program, vertexShader);
    glAttachShader(program, fragmentShader);
    glLinkProgram(program);
    
    GLint linked;
    glGetProgramiv(program, GL_LINK_STATUS, &linked);
    if (!linked) {
        GLint infoLen = 0;
        glGetProgramiv(program, GL_INFO_LOG_LENGTH, &infoLen);
        if (infoLen > 1) {
            char* infoLog = (char*)malloc(infoLen);
            glGetProgramInfoLog(program, infoLen, NULL, infoLog);
            LOGE("程序链接错误: %s", infoLog);
            free(infoLog);
        }
        glDeleteProgram(program);
        glDeleteShader(vertexShader);
        glDeleteShader(fragmentShader);
        return 0;
    }
    
    g_position_attrib = glGetAttribLocation(program, "vPosition");
    if (g_position_attrib == -1) {
        LOGI("找不到vPosition属性，尝试其他名字...");
        // 尝试其他可能的属性名
        const char* possible_names[] = {"position", "a_position", "Position", "aPosition", NULL};
        for (int i = 0; possible_names[i]; i++) {
            g_position_attrib = glGetAttribLocation(program, possible_names[i]);
            if (g_position_attrib != -1) {
                LOGI("找到属性: %s = %d", possible_names[i], g_position_attrib);
                break;
            }
        }
    }
    
    glDeleteShader(vertexShader);
    glDeleteShader(fragmentShader);
    
    return program;
}

// 初始化OpenGL资源
static bool initGLResources() {
    if (g_initialized) return true;
    
    LOGI("初始化OpenGL资源...");
    
    // 创建着色器程序
    g_program = createProgram();
    if (!g_program) {
        LOGE("创建着色器程序失败");
        return false;
    }
    
    // 创建圆形顶点数据
    const int segments = 32;
    const int vertex_count = segments + 2; // 中心 + 圆周点 + 重复第一个点
    float vertices[vertex_count * 3];
    
    // 中心点
    vertices[0] = 0.0f;
    vertices[1] = 0.0f;
    vertices[2] = 0.0f;
    
    // 圆周点
    for (int i = 0; i <= segments; i++) {
        float angle = 2.0f * M_PI * i / segments;
        int idx = 3 + i * 3;
        vertices[idx] = 0.3f * cosf(angle);
        vertices[idx + 1] = 0.3f * sinf(angle);
        vertices[idx + 2] = 0.0f;
    }
    
    // 创建顶点缓冲区
    glGenBuffers(1, &g_vertex_buffer);
    glBindBuffer(GL_ARRAY_BUFFER, g_vertex_buffer);
    glBufferData(GL_ARRAY_BUFFER, sizeof(vertices), vertices, GL_STATIC_DRAW);
    
    // 创建索引
    GLushort indices[vertex_count];
    for (int i = 0; i < vertex_count; i++) {
        indices[i] = i;
    }
    
    // 创建索引缓冲区
    glGenBuffers(1, &g_index_buffer);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, g_index_buffer);
    glBufferData(GL_ELEMENT_ARRAY_BUFFER, sizeof(indices), indices, GL_STATIC_DRAW);
    
    // 解绑
    glBindBuffer(GL_ARRAY_BUFFER, 0);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, 0);
    
    // 清除OpenGL错误
    while (glGetError() != GL_NO_ERROR);
    
    g_initialized = true;
    LOGI("OpenGL资源初始化成功");
    return true;
}

// 简单绘制函数：使用OpenGL ES 2.0兼容的方式
static void drawRedCircle() {
    if (g_drawing) return;
    g_drawing = true;
    
    // 延迟绘制
    g_frame_count++;
    if (g_frame_count < DRAW_INTERVAL) {
        g_drawing = false;
        return;
    }
    g_frame_count = 0;
    
    if (!g_initialized) {
        if (!initGLResources()) {
            g_drawing = false;
            return;
        }
    }
    
    // 保存当前OpenGL状态
    GLint prev_program;
    GLint prev_array_buffer;
    GLint prev_element_buffer;
    GLboolean prev_depth_test;
    GLboolean prev_blend;
    GLboolean prev_cull_face;
    
    glGetIntegerv(GL_CURRENT_PROGRAM, &prev_program);
    glGetIntegerv(GL_ARRAY_BUFFER_BINDING, &prev_array_buffer);
    glGetIntegerv(GL_ELEMENT_ARRAY_BUFFER_BINDING, &prev_element_buffer);
    prev_depth_test = glIsEnabled(GL_DEPTH_TEST);
    prev_blend = glIsEnabled(GL_BLEND);
    prev_cull_face = glIsEnabled(GL_CULL_FACE);
    
    // 设置绘制状态
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_CULL_FACE);
    glEnable(GL_BLEND);
    glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
    
    // 使用我们的着色器程序
    glUseProgram(g_program);
    
    // 绑定缓冲区
    glBindBuffer(GL_ARRAY_BUFFER, g_vertex_buffer);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, g_index_buffer);
    
    // 设置顶点属性
    if (g_position_attrib != -1) {
        glEnableVertexAttribArray(g_position_attrib);
        glVertexAttribPointer(g_position_attrib, 3, GL_FLOAT, GL_FALSE, 0, 0);
        
        // 绘制圆形
        glDrawElements(GL_TRIANGLE_FAN, 34, GL_UNSIGNED_SHORT, 0); // 32+2
        
        glDisableVertexAttribArray(g_position_attrib);
    } else {
        LOGE("无法设置顶点属性");
    }
    
    // 恢复OpenGL状态
    glUseProgram(prev_program);
    glBindBuffer(GL_ARRAY_BUFFER, prev_array_buffer);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, prev_element_buffer);
    
    if (prev_depth_test) glEnable(GL_DEPTH_TEST);
    else glDisable(GL_DEPTH_TEST);
    
    if (prev_blend) glEnable(GL_BLEND);
    else glDisable(GL_BLEND);
    
    if (prev_cull_face) glEnable(GL_CULL_FACE);
    else glDisable(GL_CULL_FACE);
    
    // 检查OpenGL错误
    GLenum error = glGetError();
    if (error != GL_NO_ERROR) {
        LOGE("OpenGL错误: 0x%X", error);
        // 清除错误
        while (glGetError() != GL_NO_ERROR);
    }
    
    g_drawing = false;
}

// Hook Minecraft PE特定的渲染函数
static void* hooked_mce_render_frame(void* render_system, void* render_info) {
    // 先调用原始函数
    void* result = nullptr;
    if (original_mce_render_frame) {
        result = original_mce_render_frame(render_system, render_info);
    }
    
    // 绘制红色圆形
    drawRedCircle();
    
    return result;
}

static void* hooked_mce_draw_jobs(void* render_system, void* render_info) {
    // 先调用原始函数
    void* result = nullptr;
    if (original_mce_draw_jobs) {
        result = original_mce_draw_jobs(render_system, render_info);
    }
    
    // 绘制红色圆形
    drawRedCircle();
    
    return result;
}

// 在Minecraft PE库中搜索函数
static void* findFunctionInMemory(void* lib_handle, const char* function_name) {
    void* func_addr = dlsym(lib_handle, function_name);
    if (func_addr) {
        LOGI("找到函数 %s: %p", function_name, func_addr);
        return func_addr;
    }
    
    LOGI("函数 %s 未找到", function_name);
    return nullptr;
}

// 获取libminecraftpe.so的句柄
static void* getMinecraftLibHandle() {
    // 方法1：直接尝试打开
    void* handle = dlopen("libminecraftpe.so", RTLD_LAZY);
    if (handle) {
        LOGI("成功打开libminecraftpe.so: %p", handle);
        return handle;
    }
    
    // 方法2：从maps查找
    LOGI("直接打开失败，尝试从maps查找...");
    
    FILE* maps = fopen("/proc/self/maps", "r");
    if (!maps) {
        LOGE("无法打开/proc/self/maps");
        return nullptr;
    }
    
    char line[512];
    while (fgets(line, sizeof(line), maps)) {
        if (strstr(line, "libminecraftpe.so") && strstr(line, "r-xp")) {
            // 提取路径
            char* path_start = strchr(line, '/');
            if (path_start) {
                // 移除换行符
                char* newline = strchr(path_start, '\n');
                if (newline) *newline = '\0';
                
                LOGI("尝试打开: %s", path_start);
                handle = dlopen(path_start, RTLD_LAZY);
                if (handle) {
                    LOGI("成功打开库: %p", handle);
                    fclose(maps);
                    return handle;
                }
            }
        }
    }
    
    fclose(maps);
    LOGE("找不到libminecraftpe.so");
    return nullptr;
}

// Hook Minecraft PE特定的函数
static bool hookMinecraftFunctions(void* lib_handle) {
    if (!lib_handle) return false;
    
    // Minecraft PE常见的渲染函数
    const char* minecraft_functions[] = {
        "_ZN3mce12RenderSystem12renderFrameERKNS_10RenderInfoE",
        "_ZN3mce12RenderSystem8drawJobsERKNS_10RenderInfoE",
        "_ZN3mce12RenderSystem4drawERKNS_10RenderInfoE",
        "_ZN14MinecraftGame6renderEv",
        "_ZN9UIRenderer6renderEv",
        "_ZN12GameRenderer6renderERK11RenderParams",
        nullptr
    };
    
    for (int i = 0; minecraft_functions[i]; i++) {
        void* func_addr = findFunctionInMemory(lib_handle, minecraft_functions[i]);
        if (func_addr) {
            LOGI("尝试Hook函数: %s", minecraft_functions[i]);
            
            // 根据函数名选择Hook目标
            if (strstr(minecraft_functions[i], "renderFrame")) {
                A64HookFunction(func_addr, (void*)hooked_mce_render_frame, 
                               (void**)&original_mce_render_frame);
                
                if (original_mce_render_frame) {
                    LOGI("成功Hook Minecraft renderFrame函数!");
                    g_hook_success = true;
                    return true;
                }
            } 
            else if (strstr(minecraft_functions[i], "drawJobs")) {
                A64HookFunction(func_addr, (void*)hooked_mce_draw_jobs, 
                               (void**)&original_mce_draw_jobs);
                
                if (original_mce_draw_jobs) {
                    LOGI("成功Hook Minecraft drawJobs函数!");
                    g_hook_success = true;
                    return true;
                }
            }
            else {
                // 其他函数统一处理
                A64HookFunction(func_addr, (void*)hooked_mce_render_frame, 
                               (void**)&original_mce_render_frame);
                
                if (original_mce_render_frame) {
                    LOGI("成功Hook Minecraft函数: %s", minecraft_functions[i]);
                    g_hook_success = true;
                    return true;
                }
            }
        }
    }
    
    return false;
}

// 初始化Hook
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TestUi_inith(JNIEnv* env, jobject thiz) {
    if (g_hook_initialized) {
        LOGI("Hook已经初始化");
        return;
    }
    
    LOGI("开始初始化Minecraft PE专用Hook...");
    
    // 获取Minecraft库句柄
    void* mc_lib = getMinecraftLibHandle();
    if (!mc_lib) {
        LOGE("无法获取libminecraftpe.so句柄");
        return;
    }
    
    // 尝试Hook Minecraft PE特定的函数
    if (hookMinecraftFunctions(mc_lib)) {
        LOGI("成功Hook Minecraft PE内部函数!");
        g_hook_initialized = true;
    } else {
        LOGE("Hook Minecraft函数失败");
        
        // 备选方案：尝试Hook一些已知的导出函数
        LOGI("尝试备选方案...");
        
        // Minecraft可能导出的其他函数
        const char* backup_functions[] = {
            "Java_com_mojang_minecraftpe_MainActivity_nativeOnResume",
            "Java_com_mojang_minecraftpe_MainActivity_nativeOnPause",
            "nativeOnResume",
            "nativeOnPause",
            nullptr
        };
        
        for (int i = 0; backup_functions[i]; i++) {
            void* func_addr = dlsym(mc_lib, backup_functions[i]);
            if (func_addr) {
                LOGI("找到备选函数 %s: %p", backup_functions[i], func_addr);
                
                // Hook这些函数，虽然它们不是渲染函数，但可以测试Hook是否工作
                A64HookFunction(func_addr, (void*)hooked_mce_render_frame, 
                               (void**)&original_mce_render_frame);
                
                if (original_mce_render_frame) {
                    LOGI("成功Hook备选函数");
                    g_hook_success = true;
                    g_hook_initialized = true;
                    break;
                }
            }
        }
    }
    
    LOGI("Hook初始化完成，状态: %s", g_hook_success ? "成功" : "失败");
}

// 启用/禁用绘制
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TestUi_setDrawEnabled(JNIEnv* env, jobject thiz, jboolean enabled) {
    g_hook_success = (enabled == JNI_TRUE);
    LOGI("设置绘制状态: %s", g_hook_success ? "启用" : "禁用");
}

// 检查Hook状态
extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_xposedfloatingwindow_TestUi_isHookInitialized(JNIEnv* env, jobject thiz) {
    return g_hook_initialized ? JNI_TRUE : JNI_FALSE;
}

// 检查Hook是否成功
extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_xposedfloatingwindow_TestUi_isHookSuccessful(JNIEnv* env, jobject thiz) {
    return g_hook_success ? JNI_TRUE : JNI_FALSE;
}

// 测试绘制
extern "C" JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TestUi_testDraw(JNIEnv* env, jobject thiz) {
    LOGI("测试绘制");
    drawRedCircle();
}