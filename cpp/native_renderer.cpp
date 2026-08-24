#include <jni.h>
#include <android/log.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <EGL/egl.h>
#include <EGL/eglext.h>
#include <GLES3/gl32.h>
#include <unistd.h>
#include <pthread.h>
#include <atomic>
#include <chrono>
#include "global_time.h"
#include "global_colors.h"  // 添加全局颜色头文件

#define LOG_TAG "NativeRenderer"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

// 使用现代 OpenGL ES 3.2 的着色器代码
static const char VERTEX_SHADER[] =
    "#version 320 es\n"
    "layout (location = 0) in vec4 aPosition;\n"
    "layout (location = 1) in vec2 aTexCoord;\n"
    "out vec2 vTexCoord;\n"
    "void main() {\n"
    "    gl_Position = aPosition;\n"
    "    vTexCoord = aTexCoord;\n"
    "}";

// 在 FRAGMENT_SHADER 中使用全局颜色
static const char FRAGMENT_SHADER[] =
    "#version 320 es\n"
    "precision highp float;\n"
    "in vec2 vTexCoord;\n"
    "uniform float uTime;\n"
    "uniform int uType;\n"
    "uniform vec3 uBlueColor;\n"    // 添加蓝色颜色uniform
    "uniform vec3 uPinkColor;\n"    // 添加粉色颜色uniform
    "out vec4 fragColor;\n"
    "\n"
    "void main() {\n"
    "    vec2 uv = vTexCoord;\n"
    "    \n"
    "    // 使用全局颜色\n"
    "    vec3 blueColor = uBlueColor;\n"
    "    vec3 pinkColor = uPinkColor;\n"
    "    \n"
    "    float time = uTime * 0.5;\n"
    "    \n"
    "    // 根据类型选择渐变方向\n"
    "    float gradient;\n"
    "    if (uType == 0) {\n"         // 拖拽区域：横向渐变\n"
    "        gradient = uv.x + sin(time) * 0.3;\n"
    "    } else if (uType == 1) {\n"  // 功能栏：横向渐变\n"
    "        gradient = uv.x + sin(time) * 0.2;\n"
    "    } else if (uType == 2) {\n"  // 边框：纵向渐变\n"
    "        gradient = uv.y + cos(time) * 0.4;\n"
    "    } else if (uType == 6) {\n"  // 滑轨：使用和拖拽区域一样的颜色和效果\n"
    "        gradient = uv.x + sin(time) * 0.3;\n"  // 和拖拽区域相同的动态效果\n"
    "    } else if (uType == 7) {\n"  // 文字渐变：特殊的文字渐变效果\n"
    "        gradient = uv.x + sin(time * 1.5) * 0.4;\n"  // 更快的动态效果\n"
    "    } else if (uType == 8) {\n"  // 文字边框渐变：环绕边框的渐变效果\n"
    "        // 为边框设计环绕渐变效果\n"
    "        float borderWidth = 0.1;\n"  // 边框宽度比例\n"
    "        \n"
    "        // 计算到边缘的距离\n"
    "        float distToLeft = uv.x;\n"
    "        float distToRight = 1.0 - uv.x;\n"
    "        float distToTop = uv.y;\n"
    "        float distToBottom = 1.0 - uv.y;\n"
    "        \n"
    "        // 确定当前像素在边框的哪一侧\n"
    "        if (distToLeft < borderWidth) {\n"  // 左边框\n"
    "            gradient = distToLeft / borderWidth + sin(time) * 0.3;\n"
    "        } else if (distToRight < borderWidth) {\n"  // 右边框\n"
    "            gradient = distToRight / borderWidth + cos(time) * 0.3;\n"
    "        } else if (distToTop < borderWidth) {\n"  // 上边框\n"
    "            gradient = distToTop / borderWidth + sin(time * 1.2) * 0.3;\n"
    "        } else if (distToBottom < borderWidth) {\n"  // 下边框\n"
    "            gradient = distToBottom / borderWidth + cos(time * 1.2) * 0.3;\n"
    "        } else {\n"  // 内部区域透明\n"
    "            fragColor = vec4(0.0, 0.0, 0.0, 0.0);\n"
    "            return;\n"
    "        }\n"
    "    } else {\n"                  // 其他：默认横向\n"
    "        gradient = uv.x + sin(time) * 0.3;\n"
    "    }\n"
    "    \n"
    "    gradient = clamp(gradient, 0.0, 1.0);\n"
    "    \n"
    "    vec3 color = mix(blueColor, pinkColor, gradient);\n"
    "    \n"
    "    // 调整亮度和透明度\n"
    "    float alpha = 1.0;\n"
    "    if(uType == 0) {\n"         // 拖拽区域\n"
    "        alpha = 0.9;\n"
    "        color = mix(color, vec3(1.0), 0.1);\n"
    "    } else if(uType == 1) {\n"  // 功能栏\n"
    "        alpha = 0.85;\n"
    "        color = mix(color, vec3(1.0), 0.15);\n"
    "    } else if(uType == 2) {\n"  // 边框\n"
    "        color = mix(color, vec3(1.0), 0.2);\n"
    "        color += vec3(0.1 * sin(time * 2.0));\n"
    "    } else if(uType == 6) {\n"  // 滑轨\n"
    "        alpha = 0.9;\n"
    "        color = mix(color, vec3(1.0), 0.1);\n"
    "    } else if(uType == 7) {\n"  // 文字渐变\n"
    "        alpha = 1.0;\n"
    "        color = mix(color, vec3(1.0), 0.05);\n"
    "        color += vec3(0.1 * sin(time * 3.0));\n"
    "    } else if(uType == 8) {\n"  // 文字边框渐变\n"
    "        alpha = 1.0;\n"         // 边框完全不透明\n"
    "        // 增强边框颜色的饱和度\n"
    "        color = mix(color, vec3(1.0), 0.1);\n"
    "        // 添加动态闪烁效果\n"
    "        color += vec3(0.15 * sin(time * 2.5));\n"
    "    }\n"
    "    \n"
    "    fragColor = vec4(color, alpha);\n"
    "}";

// 顶点数据
static const float VERTICES[] = {
    -1.0f, -1.0f, 0.0f,
     1.0f, -1.0f, 0.0f,
    -1.0f,  1.0f, 0.0f,
     1.0f,  1.0f, 0.0f
};

static const float TEX_COORDS[] = {
    0.0f, 0.0f,
    1.0f, 0.0f,
    0.0f, 1.0f,
    1.0f, 1.0f
};

class NativeRenderer {
public:
    EGLDisplay eglDisplay = EGL_NO_DISPLAY;
    EGLContext eglContext = EGL_NO_CONTEXT;
    EGLSurface eglSurface = EGL_NO_SURFACE;
    ANativeWindow* nativeWindow = nullptr;
    
    GLuint program = 0;
    GLuint vao = 0;
    GLuint vbo[2] = {0, 0};
    
    GLint positionHandle = -1;
    GLint texCoordHandle = -1;
    GLint timeHandle = -1;
    GLint typeHandle = -1;
    GLint blueColorHandle = -1;  // 添加蓝色颜色uniform位置
    GLint pinkColorHandle = -1;  // 添加粉色颜色uniform位置
    
    int width = 0;
    int height = 0;
    int type = 0;
    
    std::atomic<bool> isRunning{false};
    pthread_t renderThread = 0;
    JavaVM* javaVM = nullptr;
    jobject javaRenderer = nullptr;
    
    ~NativeRenderer() {
        cleanup();
    }
    
private:
    void cleanup() {
        if (vao) {
            glDeleteVertexArrays(1, &vao);
            vao = 0;
        }
        if (vbo[0] || vbo[1]) {
            glDeleteBuffers(2, vbo);
            vbo[0] = vbo[1] = 0;
        }
        if (program) {
            glDeleteProgram(program);
            program = 0;
        }
        
        if (eglDisplay != EGL_NO_DISPLAY) {
            eglMakeCurrent(eglDisplay, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
            if (eglSurface != EGL_NO_SURFACE) {
                eglDestroySurface(eglDisplay, eglSurface);
                eglSurface = EGL_NO_SURFACE;
            }
            if (eglContext != EGL_NO_CONTEXT) {
                eglDestroyContext(eglDisplay, eglContext);
                eglContext = EGL_NO_CONTEXT;
            }
            eglTerminate(eglDisplay);
            eglDisplay = EGL_NO_DISPLAY;
        }
        
        if (nativeWindow) {
            ANativeWindow_release(nativeWindow);
            nativeWindow = nullptr;
        }
    }
};

// 检查 EGL 错误
bool checkEGLError(const char* operation) {
    EGLint error = eglGetError();
    if (error != EGL_SUCCESS) {
        LOGE("%s failed with EGL error: 0x%X", operation, error);
        return false;
    }
    return true;
}

// 检查 GL 错误
bool checkGLError(const char* operation) {
    GLenum error = glGetError();
    if (error != GL_NO_ERROR) {
        LOGE("%s failed with GL error: 0x%X", operation, error);
        return false;
    }
    return true;
}

// 编译着色器
GLuint compileShader(GLenum type, const char* source) {
    GLuint shader = glCreateShader(type);
    if (shader == 0) {
        LOGE("Failed to create shader");
        return 0;
    }
    
    glShaderSource(shader, 1, &source, NULL);
    glCompileShader(shader);
    
    GLint compiled;
    glGetShaderiv(shader, GL_COMPILE_STATUS, &compiled);
    if (!compiled) {
        GLchar infoLog[512];
        glGetShaderInfoLog(shader, sizeof(infoLog), NULL, infoLog);
        LOGE("Shader compilation failed: %s", infoLog);
        glDeleteShader(shader);
        return 0;
    }
    return shader;
}

// 初始化着色器程序
bool initShaders(NativeRenderer* renderer) {
    GLuint vertexShader = compileShader(GL_VERTEX_SHADER, VERTEX_SHADER);
    if (!vertexShader) return false;
    
    GLuint fragmentShader = compileShader(GL_FRAGMENT_SHADER, FRAGMENT_SHADER);
    if (!fragmentShader) {
        glDeleteShader(vertexShader);
        return false;
    }
    
    renderer->program = glCreateProgram();
    if (renderer->program == 0) {
        LOGE("Failed to create program");
        glDeleteShader(vertexShader);
        glDeleteShader(fragmentShader);
        return false;
    }
    
    glAttachShader(renderer->program, vertexShader);
    glAttachShader(renderer->program, fragmentShader);
    glLinkProgram(renderer->program);
    
    GLint linked;
    glGetProgramiv(renderer->program, GL_LINK_STATUS, &linked);
    if (!linked) {
        GLchar infoLog[512];
        glGetProgramInfoLog(renderer->program, sizeof(infoLog), NULL, infoLog);
        LOGE("Program linking failed: %s", infoLog);
        glDeleteShader(vertexShader);
        glDeleteShader(fragmentShader);
        return false;
    }
    
    renderer->positionHandle = glGetAttribLocation(renderer->program, "aPosition");
    renderer->texCoordHandle = glGetAttribLocation(renderer->program, "aTexCoord");
    renderer->timeHandle = glGetUniformLocation(renderer->program, "uTime");
    renderer->typeHandle = glGetUniformLocation(renderer->program, "uType");
    renderer->blueColorHandle = glGetUniformLocation(renderer->program, "uBlueColor");
    renderer->pinkColorHandle = glGetUniformLocation(renderer->program, "uPinkColor");
    
    glDeleteShader(vertexShader);
    glDeleteShader(fragmentShader);
    
    return checkGLError("initShaders");
}

// 初始化顶点数据
bool initVertexData(NativeRenderer* renderer) {
    glGenVertexArrays(1, &renderer->vao);
    glGenBuffers(2, renderer->vbo);
    
    if (renderer->vao == 0 || renderer->vbo[0] == 0 || renderer->vbo[1] == 0) {
        LOGE("Failed to generate vertex array or buffers");
        return false;
    }
    
    glBindVertexArray(renderer->vao);
    
    // 位置数据
    glBindBuffer(GL_ARRAY_BUFFER, renderer->vbo[0]);
    glBufferData(GL_ARRAY_BUFFER, sizeof(VERTICES), VERTICES, GL_STATIC_DRAW);
    glEnableVertexAttribArray(renderer->positionHandle);
    glVertexAttribPointer(renderer->positionHandle, 3, GL_FLOAT, GL_FALSE, 0, 0);
    
    // 纹理坐标数据
    glBindBuffer(GL_ARRAY_BUFFER, renderer->vbo[1]);
    glBufferData(GL_ARRAY_BUFFER, sizeof(TEX_COORDS), TEX_COORDS, GL_STATIC_DRAW);
    glEnableVertexAttribArray(renderer->texCoordHandle);
    glVertexAttribPointer(renderer->texCoordHandle, 2, GL_FLOAT, GL_FALSE, 0, 0);
    
    glBindVertexArray(0);
    
    return checkGLError("initVertexData");
}

// 初始化 EGL
bool initEGL(NativeRenderer* renderer) {
    // 获取默认显示
    renderer->eglDisplay = eglGetDisplay(EGL_DEFAULT_DISPLAY);
    if (renderer->eglDisplay == EGL_NO_DISPLAY) {
        LOGE("Failed to get EGL display");
        return false;
    }
    
    // 初始化 EGL
    EGLint major, minor;
    if (!eglInitialize(renderer->eglDisplay, &major, &minor)) {
        LOGE("Failed to initialize EGL");
        return false;
    }
    LOGI("EGL initialized: version %d.%d", major, minor);
    
    // 选择配置 - 使用最新的 OpenGL ES 3.2
    const EGLint configAttribs[] = {
        EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT_KHR,
        EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
        EGL_RED_SIZE, 8,
        EGL_GREEN_SIZE, 8,
        EGL_BLUE_SIZE, 8,
        EGL_ALPHA_SIZE, 8,
        EGL_DEPTH_SIZE, 0,
        EGL_STENCIL_SIZE, 0,
        EGL_NONE
    };
    
    EGLConfig config;
    EGLint numConfigs;
    if (!eglChooseConfig(renderer->eglDisplay, configAttribs, &config, 1, &numConfigs)) {
        LOGE("Failed to choose EGL config");
        return false;
    }
    
    if (numConfigs == 0) {
        LOGE("No suitable EGL config found");
        return false;
    }
    
    // 创建上下文 - 使用 OpenGL ES 3.2
    const EGLint contextAttribs[] = {
        EGL_CONTEXT_MAJOR_VERSION, 3,
        EGL_CONTEXT_MINOR_VERSION, 2,
        EGL_NONE
    };
    
    renderer->eglContext = eglCreateContext(renderer->eglDisplay, config, 
                                           EGL_NO_CONTEXT, contextAttribs);
    if (renderer->eglContext == EGL_NO_CONTEXT) {
        LOGE("Failed to create EGL context");
        return false;
    }
    
    // 创建表面
    renderer->eglSurface = eglCreateWindowSurface(renderer->eglDisplay, config, 
                                                 renderer->nativeWindow, NULL);
    if (renderer->eglSurface == EGL_NO_SURFACE) {
        LOGE("Failed to create EGL surface");
        return false;
    }
    
    // 设置当前上下文
    if (!eglMakeCurrent(renderer->eglDisplay, renderer->eglSurface, 
                       renderer->eglSurface, renderer->eglContext)) {
        LOGE("Failed to make EGL context current");
        return false;
    }
    
    // 关闭垂直同步以获得最大帧率
    eglSwapInterval(renderer->eglDisplay, 0);
    
    return checkEGLError("initEGL");
}

// 将HSV颜色转换为RGB颜色
void getGlobalColors(float* blueColor, float* pinkColor) {
    // 获取全局HSV颜色
    const float* blueHSV = getBlueColor();
    const float* pinkHSV = getPinkColor();
    
    // 转换为RGB
    hsvToRgb(blueHSV[0], blueHSV[1], blueHSV[2], blueColor[0], blueColor[1], blueColor[2]);
    hsvToRgb(pinkHSV[0], pinkHSV[1], pinkHSV[2], pinkColor[0], pinkColor[1], pinkColor[2]);
}

// 渲染循环
void* renderThread(void* arg) {
    NativeRenderer* renderer = static_cast<NativeRenderer*>(arg);
    JNIEnv* env = nullptr;
    
    // 附加到JavaVM
    if (renderer->javaVM->AttachCurrentThread(&env, NULL) != JNI_OK) {
        LOGE("Failed to attach thread to JVM");
        return NULL;
    }
    
    // 初始化 EGL
    if (!initEGL(renderer)) {
        LOGE("Failed to initialize EGL");
        renderer->javaVM->DetachCurrentThread();
        return NULL;
    }
    
    // 输出 GL 信息
    const GLubyte* glVersion = glGetString(GL_VERSION);
    const GLubyte* glRenderer = glGetString(GL_RENDERER);
    const GLubyte* glVendor = glGetString(GL_VENDOR);
    LOGI("OpenGL ES Version: %s", glVersion);
    LOGI("OpenGL ES Renderer: %s", glRenderer);
    LOGI("OpenGL ES Vendor: %s", glVendor);
    
    // 初始化 OpenGL 状态
    glClearColor(0.0f, 0.0f, 0.0f, 0.0f);
    glEnable(GL_BLEND);
    glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
    
    // 初始化着色器
    if (!initShaders(renderer)) {
        LOGE("Failed to initialize shaders");
        renderer->javaVM->DetachCurrentThread();
        return NULL;
    }
    
    // 初始化顶点数据
    if (!initVertexData(renderer)) {
        LOGE("Failed to initialize vertex data");
        renderer->javaVM->DetachCurrentThread();
        return NULL;
    }
    
    LOGI("Renderer initialized successfully, starting render loop");
    
    // 渲染循环 - 使用全局时间戳
    while (renderer->isRunning.load()) {
        // 检查表面是否仍然有效
        if (!eglQuerySurface(renderer->eglDisplay, renderer->eglSurface, EGL_WIDTH, &renderer->width) ||
            !eglQuerySurface(renderer->eglDisplay, renderer->eglSurface, EGL_HEIGHT, &renderer->height)) {
            LOGE("EGL surface is no longer valid");
            break;
        }
        
        if (renderer->width <= 0 || renderer->height <= 0) {
            usleep(10000); // 等待表面有效
            continue;
        }
        
        glViewport(0, 0, renderer->width, renderer->height);
        glClear(GL_COLOR_BUFFER_BIT);
        
        glUseProgram(renderer->program);
        glBindVertexArray(renderer->vao);
        
        // 使用全局时间戳计算时间
        auto currentTime = std::chrono::high_resolution_clock::now();
        auto elapsed = std::chrono::duration_cast<std::chrono::milliseconds>(
            currentTime - g_globalStartTime).count();
        float time = elapsed / 1000.0f;
        
        // 获取全局颜色并设置uniform
        float blueColor[3], pinkColor[3];
        getGlobalColors(blueColor, pinkColor);
        
        glUniform1f(renderer->timeHandle, time);
        glUniform1i(renderer->typeHandle, renderer->type);
        glUniform3f(renderer->blueColorHandle, blueColor[0], blueColor[1], blueColor[2]);
        glUniform3f(renderer->pinkColorHandle, pinkColor[0], pinkColor[1], pinkColor[2]);
        
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
        
        // 检查 GL 错误
        if (!checkGLError("render frame")) {
            break;
        }
        
        // 交换缓冲区
        if (!eglSwapBuffers(renderer->eglDisplay, renderer->eglSurface)) {
            EGLint error = eglGetError();
            if (error == EGL_BAD_SURFACE || error == EGL_CONTEXT_LOST) {
                LOGE("EGL surface lost, stopping renderer");
                break;
            }
        }
        
        // 短暂的休眠以减少 CPU 使用率
        usleep(5000);
    }
    
    LOGI("Render loop ended");
    renderer->javaVM->DetachCurrentThread();
    return NULL;
}

// JNI方法实现
extern "C" {

JNIEXPORT jlong JNICALL
Java_com_example_xposedfloatingwindow_UiColorModule_00024NativeRenderer_nativeCreateRenderer(
    JNIEnv* env, jobject thiz, jobject surface, jint width, jint height, jint type) {
    
    // 创建新的渲染器实例
    NativeRenderer* renderer = new (std::nothrow) NativeRenderer();
    if (!renderer) {
        LOGE("Failed to allocate NativeRenderer");
        return 0;
    }
    
    // 获取本地窗口
    renderer->nativeWindow = ANativeWindow_fromSurface(env, surface);
    if (!renderer->nativeWindow) {
        LOGE("Failed to get native window from surface");
        delete renderer;
        return 0;
    }
    
    renderer->width = width;
    renderer->height = height;
    renderer->type = type;
    renderer->isRunning = false;
    
    // 保存 Java 对象引用
    renderer->javaRenderer = env->NewGlobalRef(thiz);
    if (!renderer->javaRenderer) {
        LOGE("Failed to create global reference");
        ANativeWindow_release(renderer->nativeWindow);
        delete renderer;
        return 0;
    }
    
    // 获取 JavaVM
    if (env->GetJavaVM(&renderer->javaVM) != JNI_OK) {
        LOGE("Failed to get JavaVM");
        env->DeleteGlobalRef(renderer->javaRenderer);
        ANativeWindow_release(renderer->nativeWindow);
        delete renderer;
        return 0;
    }
    
    LOGI("NativeRenderer created successfully: %dx%d, type: %d", width, height, type);
    return reinterpret_cast<jlong>(renderer);
}

JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_UiColorModule_00024NativeRenderer_nativeStartRendering(
    JNIEnv* env, jobject thiz, jlong native_ptr) {
    
    NativeRenderer* renderer = reinterpret_cast<NativeRenderer*>(native_ptr);
    if (!renderer) {
        LOGE("Invalid native pointer in startRendering");
        return;
    }
    
    if (renderer->isRunning.load()) {
        LOGI("Renderer is already running");
        return;
    }
    
    renderer->isRunning = true;
    int result = pthread_create(&renderer->renderThread, NULL, renderThread, renderer);
    if (result != 0) {
        LOGE("Failed to create render thread: %d", result);
        renderer->isRunning = false;
    } else {
        LOGI("Render thread started successfully");
    }
}

JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_UiColorModule_00024NativeRenderer_nativeStopRendering(
    JNIEnv* env, jobject thiz, jlong native_ptr) {
    
    NativeRenderer* renderer = reinterpret_cast<NativeRenderer*>(native_ptr);
    if (!renderer) {
        LOGE("Invalid native pointer in stopRendering");
        return;
    }
    
    if (!renderer->isRunning.load()) {
        LOGI("Renderer is not running");
        return;
    }
    
    LOGI("Stopping renderer...");
    renderer->isRunning = false;
    
    if (renderer->renderThread) {
        pthread_join(renderer->renderThread, NULL);
        renderer->renderThread = 0;
        LOGI("Render thread stopped");
    }
    
    // 清理 Java 引用
    if (renderer->javaRenderer) {
        env->DeleteGlobalRef(renderer->javaRenderer);
        renderer->javaRenderer = nullptr;
    }
    
    delete renderer;
}

JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_UiColorModule_00024NativeRenderer_nativeUpdateSize(
    JNIEnv* env, jobject thiz, jlong native_ptr, jint width, jint height) {
    
    NativeRenderer* renderer = reinterpret_cast<NativeRenderer*>(native_ptr);
    if (renderer) {
        if (width > 0 && height > 0) {
            renderer->width = width;
            renderer->height = height;
            LOGI("Renderer size updated: %dx%d", width, height);
        } else {
            LOGE("Invalid size in updateSize: %dx%d", width, height);
        }
    }
}

JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_UiColorModule_00024NativeRenderer_nativeSetType(
    JNIEnv* env, jobject thiz, jlong native_ptr, jint type) {
    
    NativeRenderer* renderer = reinterpret_cast<NativeRenderer*>(native_ptr);
    if (renderer) {
        renderer->type = type;
        LOGI("Renderer type updated: %d", type);
    }
}

} // extern "C"