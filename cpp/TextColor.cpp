// TextColor.cpp
#include <jni.h>
#include <android/bitmap.h>
#include <android/log.h>
#include <GLES3/gl3.h>
#include <GLES3/gl32.h>
#include <cstdlib>
#include <cstring>
#include <string>
#include <chrono>
#include "global_time.h"
#include "global_colors.h"  // 添加全局颜色头文件

#define LOG_TAG "TextColorNative"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)


class NativeRenderer {
private:
    GLuint mProgram;
    GLuint mBorderProgram;
    GLuint mTextTexture;
    GLuint mBorderTexture;
    
    // 文字着色器变量位置
    GLint mPositionHandle;
    GLint mTexCoordHandle;
    GLint mMVPMatrixHandle;
    GLint mTextureHandle;
    GLint mTimeHandle;
    GLint mMixFactorHandle;
    GLint mBlueColorHandle;   // 添加蓝色颜色uniform位置
    GLint mPinkColorHandle;   // 添加粉色颜色uniform位置
    
    // 边框着色器变量位置
    GLint mBorderPositionHandle;
    GLint mBorderTexCoordHandle;
    GLint mBorderMVPMatrixHandle;
    GLint mBorderTextureHandle;
    GLint mBorderTimeHandle;
    GLint mBorderMixFactorHandle;
    GLint mBorderBlueColorHandle;   // 添加边框蓝色颜色uniform位置
    GLint mBorderPinkColorHandle;   // 添加边框粉色颜色uniform位置
    
    // 顶点缓冲区
    GLuint mVertexBuffer;
    GLuint mTexCoordBuffer;
    GLuint mIndexBuffer;
    
    GLuint mBorderVertexBuffer;
    GLuint mBorderTexCoordBuffer;
    GLuint mBorderIndexBuffer;
    
    bool mShadersInitialized;

public:
    NativeRenderer() : 
        mProgram(0),
        mBorderProgram(0),
        mTextTexture(0),
        mBorderTexture(0),
        mPositionHandle(-1),
        mTexCoordHandle(-1),
        mMVPMatrixHandle(-1),
        mTextureHandle(-1),
        mTimeHandle(-1),
        mMixFactorHandle(-1),
        mBlueColorHandle(-1),
        mPinkColorHandle(-1),
        mBorderPositionHandle(-1),
        mBorderTexCoordHandle(-1),
        mBorderMVPMatrixHandle(-1),
        mBorderTextureHandle(-1),
        mBorderTimeHandle(-1),
        mBorderMixFactorHandle(-1),
        mBorderBlueColorHandle(-1),
        mBorderPinkColorHandle(-1),
        mVertexBuffer(0),
        mTexCoordBuffer(0),
        mIndexBuffer(0),
        mBorderVertexBuffer(0),
        mBorderTexCoordBuffer(0),
        mBorderIndexBuffer(0),
        mShadersInitialized(false) {
    }

    ~NativeRenderer() {
        cleanup();
    }

    bool init() {
        if (!initShaders()) {
            LOGE("Failed to initialize shaders");
            return false;
        }
        
        if (!initBorderShaders()) {
            LOGE("Failed to initialize border shaders");
            return false;
        }
        
        if (!initBuffers()) {
            LOGE("Failed to initialize buffers");
            return false;
        }
        
        if (!initTexture()) {
            LOGE("Failed to initialize texture");
            return false;
        }
        
        LOGI("NativeRenderer initialized successfully");
        return true;
    }

    void cleanup() {
        if (mTextTexture) {
            glDeleteTextures(1, &mTextTexture);
            mTextTexture = 0;
        }
        if (mBorderTexture) {
            glDeleteTextures(1, &mBorderTexture);
            mBorderTexture = 0;
        }
        if (mProgram) {
            glDeleteProgram(mProgram);
            mProgram = 0;
        }
        if (mBorderProgram) {
            glDeleteProgram(mBorderProgram);
            mBorderProgram = 0;
        }
        if (mVertexBuffer) {
            glDeleteBuffers(1, &mVertexBuffer);
            mVertexBuffer = 0;
        }
        if (mTexCoordBuffer) {
            glDeleteBuffers(1, &mTexCoordBuffer);
            mTexCoordBuffer = 0;
        }
        if (mIndexBuffer) {
            glDeleteBuffers(1, &mIndexBuffer);
            mIndexBuffer = 0;
        }
        if (mBorderVertexBuffer) {
            glDeleteBuffers(1, &mBorderVertexBuffer);
            mBorderVertexBuffer = 0;
        }
        if (mBorderTexCoordBuffer) {
            glDeleteBuffers(1, &mBorderTexCoordBuffer);
            mBorderTexCoordBuffer = 0;
        }
        if (mBorderIndexBuffer) {
            glDeleteBuffers(1, &mBorderIndexBuffer);
            mBorderIndexBuffer = 0;
        }
    }

    void updateTextTexture(JNIEnv* env, jobject bitmap) {
        if (!bitmap) {
            LOGE("Bitmap is null");
            return;
        }

        AndroidBitmapInfo info;
        if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS) {
            LOGE("Failed to get bitmap info");
            return;
        }

        if (info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) {
            LOGE("Bitmap format is not RGBA_8888");
            return;
        }

        void* pixels;
        if (AndroidBitmap_lockPixels(env, bitmap, &pixels) != ANDROID_BITMAP_RESULT_SUCCESS) {
            LOGE("Failed to lock bitmap pixels");
            return;
        }

        // 绑定纹理
        glBindTexture(GL_TEXTURE_2D, mTextTexture);
        
        // 设置纹理参数
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        
        // 上传纹理数据
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, info.width, info.height, 0,
                    GL_RGBA, GL_UNSIGNED_BYTE, pixels);
        
        AndroidBitmap_unlockPixels(env, bitmap);
        
        LOGI("Text texture updated: %dx%d", info.width, info.height);
    }

    void updateBorderTexture(JNIEnv* env, jobject bitmap) {
        if (!bitmap) {
            LOGE("Border bitmap is null");
            return;
        }

        AndroidBitmapInfo info;
        if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS) {
            LOGE("Failed to get border bitmap info");
            return;
        }

        if (info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) {
            LOGE("Border bitmap format is not RGBA_8888");
            return;
        }

        void* pixels;
        if (AndroidBitmap_lockPixels(env, bitmap, &pixels) != ANDROID_BITMAP_RESULT_SUCCESS) {
            LOGE("Failed to lock border bitmap pixels");
            return;
        }

        // 绑定纹理
        glBindTexture(GL_TEXTURE_2D, mBorderTexture);
        
        // 设置纹理参数
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        
        // 上传纹理数据
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, info.width, info.height, 0,
                    GL_RGBA, GL_UNSIGNED_BYTE, pixels);
        
        AndroidBitmap_unlockPixels(env, bitmap);
        
        LOGI("Border texture updated: %dx%d", info.width, info.height);
    }

    void renderText(float* mvpMatrix, float mixFactor) {
        if (!mShadersInitialized) return;

        glUseProgram(mProgram);
        
        // 设置MVP矩阵
        glUniformMatrix4fv(mMVPMatrixHandle, 1, GL_FALSE, mvpMatrix);
        
        // 设置时间参数
        auto currentTime = std::chrono::high_resolution_clock::now();
        auto elapsed = std::chrono::duration_cast<std::chrono::milliseconds>(
            currentTime - g_globalStartTime).count();
        float time = elapsed / 1000.0f;
        glUniform1f(mTimeHandle, time);
        
        // 设置混合因子
        glUniform1f(mMixFactorHandle, mixFactor);
        
        // 设置全局颜色
        float blueColor[3], pinkColor[3];
        getGlobalColors(blueColor, pinkColor);
        glUniform3f(mBlueColorHandle, blueColor[0], blueColor[1], blueColor[2]);
        glUniform3f(mPinkColorHandle, pinkColor[0], pinkColor[1], pinkColor[2]);
        
        // 绑定纹理
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, mTextTexture);
        glUniform1i(mTextureHandle, 0);
        
        // 设置顶点属性
        glEnableVertexAttribArray(mPositionHandle);
        glBindBuffer(GL_ARRAY_BUFFER, mVertexBuffer);
        glVertexAttribPointer(mPositionHandle, 3, GL_FLOAT, GL_FALSE, 0, 0);
        
        glEnableVertexAttribArray(mTexCoordHandle);
        glBindBuffer(GL_ARRAY_BUFFER, mTexCoordBuffer);
        glVertexAttribPointer(mTexCoordHandle, 2, GL_FLOAT, GL_FALSE, 0, 0);
        
        // 绘制
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, mIndexBuffer);
        glDrawElements(GL_TRIANGLES, 6, GL_UNSIGNED_SHORT, 0);
        
        // 清理
        glDisableVertexAttribArray(mPositionHandle);
        glDisableVertexAttribArray(mTexCoordHandle);
    }

    void renderBorder(float* mvpMatrix, float mixFactor) {
        if (!mShadersInitialized) return;

        glUseProgram(mBorderProgram);
        
        // 设置MVP矩阵
        glUniformMatrix4fv(mBorderMVPMatrixHandle, 1, GL_FALSE, mvpMatrix);
        
        // 设置时间参数
        auto currentTime = std::chrono::high_resolution_clock::now();
        auto elapsed = std::chrono::duration_cast<std::chrono::milliseconds>(
            currentTime - g_globalStartTime).count();
        float time = elapsed / 1000.0f;
        glUniform1f(mBorderTimeHandle, time);
        
        // 设置混合因子
        glUniform1f(mBorderMixFactorHandle, mixFactor);
        
        // 设置全局颜色
        float blueColor[3], pinkColor[3];
        getGlobalColors(blueColor, pinkColor);
        glUniform3f(mBorderBlueColorHandle, blueColor[0], blueColor[1], blueColor[2]);
        glUniform3f(mBorderPinkColorHandle, pinkColor[0], pinkColor[1], pinkColor[2]);
        
        // 绑定纹理
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, mBorderTexture);
        glUniform1i(mBorderTextureHandle, 0);
        
        // 设置顶点属性
        glEnableVertexAttribArray(mBorderPositionHandle);
        glBindBuffer(GL_ARRAY_BUFFER, mBorderVertexBuffer);
        glVertexAttribPointer(mBorderPositionHandle, 3, GL_FLOAT, GL_FALSE, 0, 0);
        
        glEnableVertexAttribArray(mBorderTexCoordHandle);
        glBindBuffer(GL_ARRAY_BUFFER, mBorderTexCoordBuffer);
        glVertexAttribPointer(mBorderTexCoordHandle, 2, GL_FLOAT, GL_FALSE, 0, 0);
        
        // 绘制
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, mBorderIndexBuffer);
        glDrawElements(GL_TRIANGLES, 6, GL_UNSIGNED_SHORT, 0);
        
        // 清理
        glDisableVertexAttribArray(mBorderPositionHandle);
        glDisableVertexAttribArray(mBorderTexCoordHandle);
    }

    int getTextureId() const {
        return mTextTexture;
    }

private:
    bool initShaders() {
        // 顶点着色器
        const char* vertexShaderSource = 
            "#version 320 es\n"
            "uniform mat4 u_MVPMatrix;\n"
            "in vec4 a_Position;\n"
            "in vec2 a_TexCoord;\n"
            "out vec2 v_TexCoord;\n"
            "void main() {\n"
            "    gl_Position = u_MVPMatrix * a_Position;\n"
            "    v_TexCoord = a_TexCoord;\n"
            "}\n";

        // 片段着色器 - 使用全局颜色
        const char* fragmentShaderSource = 
            "#version 320 es\n"
            "precision mediump float;\n"
            "uniform sampler2D u_Texture;\n"
            "uniform float u_Time;\n"
            "uniform float u_MixFactor;\n"  // 混合因子 (0.0=白色, 1.0=渐变色)
            "uniform vec3 u_BlueColor;\n"   // 蓝色颜色
            "uniform vec3 u_PinkColor;\n"   // 粉色颜色
            "in vec2 v_TexCoord;\n"
            "out vec4 fragColor;\n"
            "\n"
            "void main() {\n"
            "    vec4 texColor = texture(u_Texture, v_TexCoord);\n"
            "    \n"
            "    // 白色基础颜色\n"
            "    vec3 whiteColor = vec3(1.0, 1.0, 1.0);\n"
            "    \n"
            "    // 使用全局颜色的动态渐变色效果\n"
            "    vec2 uv = v_TexCoord;\n"
            "    vec3 blueColor = u_BlueColor;\n"
            "    vec3 pinkColor = u_PinkColor;\n"
            "    \n"
            "    float time = u_Time * 0.5;\n"
            "    float gradient = uv.x + sin(time * 1.5) * 0.4;\n"
            "    gradient = clamp(gradient, 0.0, 1.0);\n"
            "    \n"
            "    vec3 gradientColor = mix(blueColor, pinkColor, gradient);\n"
            "    gradientColor += vec3(0.1 * sin(time * 3.0));\n"
            "    \n"
            "    // 根据混合因子混合白色和渐变色\n"
            "    vec3 finalColor = mix(whiteColor, gradientColor, u_MixFactor);\n"
            "    \n"
            "    // 使用纹理的alpha通道\n"
            "    fragColor = vec4(finalColor, texColor.a);\n"
            "}\n";

        LOGI("Compiling vertex shader...");
        GLuint vertexShader = compileShader(GL_VERTEX_SHADER, vertexShaderSource);
        if (!vertexShader) {
            LOGE("Failed to compile vertex shader");
            return false;
        }

        LOGI("Compiling fragment shader...");
        GLuint fragmentShader = compileShader(GL_FRAGMENT_SHADER, fragmentShaderSource);
        if (!fragmentShader) {
            LOGE("Failed to compile fragment shader");
            glDeleteShader(vertexShader);
            return false;
        }

        LOGI("Creating program...");
        mProgram = glCreateProgram();
        if (!mProgram) {
            LOGE("Failed to create program");
            glDeleteShader(vertexShader);
            glDeleteShader(fragmentShader);
            return false;
        }

        glAttachShader(mProgram, vertexShader);
        glAttachShader(mProgram, fragmentShader);
        
        LOGI("Linking program...");
        glLinkProgram(mProgram);

        GLint linkStatus;
        glGetProgramiv(mProgram, GL_LINK_STATUS, &linkStatus);
        if (!linkStatus) {
            GLchar infoLog[512];
            glGetProgramInfoLog(mProgram, sizeof(infoLog), NULL, infoLog);
            LOGE("Program linking failed: %s", infoLog);
            glDeleteProgram(mProgram);
            mProgram = 0;
            glDeleteShader(vertexShader);
            glDeleteShader(fragmentShader);
            return false;
        }

        glDeleteShader(vertexShader);
        glDeleteShader(fragmentShader);

        // 获取属性位置
        mPositionHandle = glGetAttribLocation(mProgram, "a_Position");
        mTexCoordHandle = glGetAttribLocation(mProgram, "a_TexCoord");
        mMVPMatrixHandle = glGetUniformLocation(mProgram, "u_MVPMatrix");
        mTextureHandle = glGetUniformLocation(mProgram, "u_Texture");
        mTimeHandle = glGetUniformLocation(mProgram, "u_Time");
        mMixFactorHandle = glGetUniformLocation(mProgram, "u_MixFactor");
        mBlueColorHandle = glGetUniformLocation(mProgram, "u_BlueColor");
        mPinkColorHandle = glGetUniformLocation(mProgram, "u_PinkColor");

        LOGI("Shader locations - Position: %d, TexCoord: %d, MVP: %d, Texture: %d, Time: %d, MixFactor: %d, BlueColor: %d, PinkColor: %d",
             mPositionHandle, mTexCoordHandle, mMVPMatrixHandle, mTextureHandle, mTimeHandle, mMixFactorHandle, mBlueColorHandle, mPinkColorHandle);

        // 检查是否所有必要的uniform都找到了
        if (mPositionHandle == -1 || mTexCoordHandle == -1 || mMVPMatrixHandle == -1 ||
            mTextureHandle == -1 || mTimeHandle == -1 || mMixFactorHandle == -1 ||
            mBlueColorHandle == -1 || mPinkColorHandle == -1) {
            LOGE("Failed to get some shader locations");
            return false;
        }

        mShadersInitialized = true;
        LOGI("Shaders initialized successfully with global colors");
        return true;
    }

    bool initBorderShaders() {
        // 边框顶点着色器
        const char* vertexShaderSource = 
            "#version 320 es\n"
            "uniform mat4 u_MVPMatrix;\n"
            "in vec4 a_Position;\n"
            "in vec2 a_TexCoord;\n"
            "out vec2 v_TexCoord;\n"
            "void main() {\n"
            "    gl_Position = u_MVPMatrix * a_Position;\n"
            "    v_TexCoord = a_TexCoord;\n"
            "}\n";

        // 边框片段着色器 - 使用全局颜色
        const char* fragmentShaderSource = 
            "#version 320 es\n"
            "precision mediump float;\n"
            "uniform sampler2D u_Texture;\n"
            "uniform float u_Time;\n"
            "uniform float u_MixFactor;\n"  // 混合因子
            "uniform vec3 u_BlueColor;\n"   // 蓝色颜色
            "uniform vec3 u_PinkColor;\n"   // 粉色颜色
            "in vec2 v_TexCoord;\n"
            "out vec4 fragColor;\n"
            "\n"
            "void main() {\n"
            "    vec4 texColor = texture(u_Texture, v_TexCoord);\n"
            "    \n"
            "    // 白色基础颜色\n"
            "    vec3 whiteColor = vec3(1.0, 1.0, 1.0);\n"
            "    \n"
            "    // 使用全局颜色的动态渐变色效果\n"
            "    vec2 uv = v_TexCoord;\n"
            "    vec3 blueColor = u_BlueColor;\n"
            "    vec3 pinkColor = u_PinkColor;\n"
            "    \n"
            "    float time = u_Time * 0.5;\n"
            "    float gradient = uv.x + sin(time * 1.5) * 0.4;\n"
            "    gradient = clamp(gradient, 0.0, 1.0);\n"
            "    \n"
            "    vec3 gradientColor = mix(blueColor, pinkColor, gradient);\n"
            "    gradientColor += vec3(0.1 * sin(time * 3.0));\n"
            "    \n"
            "    // 根据混合因子混合白色和渐变色\n"
            "    vec3 finalColor = mix(whiteColor, gradientColor, u_MixFactor);\n"
            "    \n"
            "    fragColor = vec4(finalColor, texColor.a);\n"
            "}\n";

        LOGI("Compiling border vertex shader...");
        GLuint vertexShader = compileShader(GL_VERTEX_SHADER, vertexShaderSource);
        if (!vertexShader) {
            LOGE("Failed to compile border vertex shader");
            return false;
        }

        LOGI("Compiling border fragment shader...");
        GLuint fragmentShader = compileShader(GL_FRAGMENT_SHADER, fragmentShaderSource);
        if (!fragmentShader) {
            LOGE("Failed to compile border fragment shader");
            glDeleteShader(vertexShader);
            return false;
        }

        LOGI("Creating border program...");
        mBorderProgram = glCreateProgram();
        if (!mBorderProgram) {
            LOGE("Failed to create border program");
            glDeleteShader(vertexShader);
            glDeleteShader(fragmentShader);
            return false;
        }

        glAttachShader(mBorderProgram, vertexShader);
        glAttachShader(mBorderProgram, fragmentShader);
        
        LOGI("Linking border program...");
        glLinkProgram(mBorderProgram);

        GLint linkStatus;
        glGetProgramiv(mBorderProgram, GL_LINK_STATUS, &linkStatus);
        if (!linkStatus) {
            GLchar infoLog[512];
            glGetProgramInfoLog(mBorderProgram, sizeof(infoLog), NULL, infoLog);
            LOGE("Border program linking failed: %s", infoLog);
            glDeleteProgram(mBorderProgram);
            mBorderProgram = 0;
            glDeleteShader(vertexShader);
            glDeleteShader(fragmentShader);
            return false;
        }

        glDeleteShader(vertexShader);
        glDeleteShader(fragmentShader);

        // 获取边框属性位置
        mBorderPositionHandle = glGetAttribLocation(mBorderProgram, "a_Position");
        mBorderTexCoordHandle = glGetAttribLocation(mBorderProgram, "a_TexCoord");
        mBorderMVPMatrixHandle = glGetUniformLocation(mBorderProgram, "u_MVPMatrix");
        mBorderTextureHandle = glGetUniformLocation(mBorderProgram, "u_Texture");
        mBorderTimeHandle = glGetUniformLocation(mBorderProgram, "u_Time");
        mBorderMixFactorHandle = glGetUniformLocation(mBorderProgram, "u_MixFactor");
        mBorderBlueColorHandle = glGetUniformLocation(mBorderProgram, "u_BlueColor");
        mBorderPinkColorHandle = glGetUniformLocation(mBorderProgram, "u_PinkColor");

        LOGI("Border shader locations - Position: %d, TexCoord: %d, MVP: %d, Texture: %d, Time: %d, MixFactor: %d, BlueColor: %d, PinkColor: %d",
             mBorderPositionHandle, mBorderTexCoordHandle, mBorderMVPMatrixHandle, mBorderTextureHandle, mBorderTimeHandle, mBorderMixFactorHandle, mBorderBlueColorHandle, mBorderPinkColorHandle);

        // 检查是否所有必要的uniform都找到了
        if (mBorderPositionHandle == -1 || mBorderTexCoordHandle == -1 || mBorderMVPMatrixHandle == -1 ||
            mBorderTextureHandle == -1 || mBorderTimeHandle == -1 || mBorderMixFactorHandle == -1 ||
            mBorderBlueColorHandle == -1 || mBorderPinkColorHandle == -1) {
            LOGE("Failed to get some border shader locations");
            return false;
        }

        LOGI("Border shaders initialized successfully with global colors");
        return true;
    }

    bool initBuffers() {
        // 顶点数据
        float vertices[] = {
            -1.0f, -1.0f, 0.0f,
             1.0f, -1.0f, 0.0f,
            -1.0f,  1.0f, 0.0f,
             1.0f,  1.0f, 0.0f
        };

        // 纹理坐标
        float texCoords[] = {
            0.0f, 1.0f,
            1.0f, 1.0f,
            0.0f, 0.0f,
            1.0f, 0.0f
        };

        // 索引数据
        unsigned short indices[] = {0, 1, 2, 1, 3, 2};

        // 创建顶点缓冲区
        glGenBuffers(1, &mVertexBuffer);
        glBindBuffer(GL_ARRAY_BUFFER, mVertexBuffer);
        glBufferData(GL_ARRAY_BUFFER, sizeof(vertices), vertices, GL_STATIC_DRAW);

        // 创建纹理坐标缓冲区
        glGenBuffers(1, &mTexCoordBuffer);
        glBindBuffer(GL_ARRAY_BUFFER, mTexCoordBuffer);
        glBufferData(GL_ARRAY_BUFFER, sizeof(texCoords), texCoords, GL_STATIC_DRAW);

        // 创建索引缓冲区
        glGenBuffers(1, &mIndexBuffer);
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, mIndexBuffer);
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, sizeof(indices), indices, GL_STATIC_DRAW);

        // 为边框创建相同的缓冲区
        glGenBuffers(1, &mBorderVertexBuffer);
        glBindBuffer(GL_ARRAY_BUFFER, mBorderVertexBuffer);
        glBufferData(GL_ARRAY_BUFFER, sizeof(vertices), vertices, GL_STATIC_DRAW);

        glGenBuffers(1, &mBorderTexCoordBuffer);
        glBindBuffer(GL_ARRAY_BUFFER, mBorderTexCoordBuffer);
        glBufferData(GL_ARRAY_BUFFER, sizeof(texCoords), texCoords, GL_STATIC_DRAW);

        glGenBuffers(1, &mBorderIndexBuffer);
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, mBorderIndexBuffer);
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, sizeof(indices), indices, GL_STATIC_DRAW);

        LOGI("Buffers initialized successfully");
        return true;
    }

    bool initTexture() {
        // 初始化文字纹理
        glGenTextures(1, &mTextTexture);
        if (!mTextTexture) {
            LOGE("Failed to generate texture");
            return false;
        }

        // 绑定默认纹理
        glBindTexture(GL_TEXTURE_2D, mTextTexture);
        
        // 设置纹理参数
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        
        // 创建默认白色纹理
        unsigned char defaultTexture[] = {255, 255, 255, 255};
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE, defaultTexture);
        
        // 初始化边框纹理
        glGenTextures(1, &mBorderTexture);
        if (!mBorderTexture) {
            LOGE("Failed to generate border texture");
            return false;
        }

        // 绑定默认边框纹理
        glBindTexture(GL_TEXTURE_2D, mBorderTexture);
        
        // 设置纹理参数
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        
        // 创建默认白色边框纹理
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE, defaultTexture);
        
        LOGI("Textures initialized successfully");
        return true;
    }

    GLuint compileShader(GLenum type, const char* source) {
        GLuint shader = glCreateShader(type);
        if (!shader) {
            LOGE("Failed to create shader");
            return 0;
        }

        glShaderSource(shader, 1, &source, NULL);
        glCompileShader(shader);

        GLint compileStatus;
        glGetShaderiv(shader, GL_COMPILE_STATUS, &compileStatus);
        if (!compileStatus) {
            GLchar infoLog[1024];
            glGetShaderInfoLog(shader, sizeof(infoLog), NULL, infoLog);
            LOGE("Shader compilation failed: %s", infoLog);
            glDeleteShader(shader);
            return 0;
        }

        LOGI("Shader compiled successfully");
        return shader;
    }

    // 获取全局颜色（HSV转RGB）
    void getGlobalColors(float* blueColor, float* pinkColor) {
        // 获取全局HSV颜色
        const float* blueHSV = getBlueColor();
        const float* pinkHSV = getPinkColor();
        
        // 转换为RGB
        hsvToRgb(blueHSV[0], blueHSV[1], blueHSV[2], blueColor[0], blueColor[1], blueColor[2]);
        hsvToRgb(pinkHSV[0], pinkHSV[1], pinkHSV[2], pinkColor[0], pinkColor[1], pinkColor[2]);
    }
};



// JNI函数实现
extern "C" {

JNIEXPORT jlong JNICALL
Java_com_example_xposedfloatingwindow_TextNative_00024TextColorJNI_nativeCreateRenderer(JNIEnv* env, jclass clazz) {
    LOGI("Creating native renderer");
    NativeRenderer* renderer = new NativeRenderer();
    if (renderer->init()) {
        LOGI("Native renderer created successfully");
        return reinterpret_cast<jlong>(renderer);
    } else {
        LOGE("Failed to initialize native renderer");
        delete renderer;
        return 0;
    }
}

JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TextNative_00024TextColorJNI_nativeDestroyRenderer(JNIEnv* env, jclass clazz, jlong nativePtr) {
    LOGI("Destroying native renderer");
    NativeRenderer* renderer = reinterpret_cast<NativeRenderer*>(nativePtr);
    if (renderer) {
        delete renderer;
    }
}

JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TextNative_00024TextColorJNI_nativeUpdateTextTexture(JNIEnv* env, jclass clazz, 
                                                                          jlong nativePtr, jobject bitmap) {
    NativeRenderer* renderer = reinterpret_cast<NativeRenderer*>(nativePtr);
    if (renderer) {
        renderer->updateTextTexture(env, bitmap);
    } else {
        LOGE("Renderer is null in nativeUpdateTextTexture");
    }
}

JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TextNative_00024TextColorJNI_nativeUpdateBorderTexture(JNIEnv* env, jclass clazz, 
                                                                            jlong nativePtr, jobject bitmap) {
    NativeRenderer* renderer = reinterpret_cast<NativeRenderer*>(nativePtr);
    if (renderer) {
        renderer->updateBorderTexture(env, bitmap);
    } else {
        LOGE("Renderer is null in nativeUpdateBorderTexture");
    }
}

JNIEXPORT jint JNICALL
Java_com_example_xposedfloatingwindow_TextNative_00024TextColorJNI_nativeGetTextureId(JNIEnv* env, jclass clazz, jlong nativePtr) {
    NativeRenderer* renderer = reinterpret_cast<NativeRenderer*>(nativePtr);
    return renderer ? renderer->getTextureId() : 0;
}

JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TextNative_00024TextColorJNI_nativeSetViewport(JNIEnv* env, jclass clazz, 
                                                                    jlong nativePtr, jint width, jint height) {
    glViewport(0, 0, width, height);
    LOGI("Viewport set to %dx%d", width, height);
}

JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TextNative_00024TextColorJNI_nativeRenderText(JNIEnv* env, jclass clazz,
                                                                   jlong nativePtr, jfloatArray mvpMatrix,
                                                                   jfloat r, jfloat g, jfloat b, jfloat a) {
    // 保持向后兼容性，调用新的渲染方法但使用固定颜色
    NativeRenderer* renderer = reinterpret_cast<NativeRenderer*>(nativePtr);
    if (renderer) {
        jfloat* matrix = env->GetFloatArrayElements(mvpMatrix, NULL);
        renderer->renderText(matrix, 0.0f); // 不使用渐变
        env->ReleaseFloatArrayElements(mvpMatrix, matrix, JNI_ABORT);
    } else {
        LOGE("Renderer is null in nativeRenderText");
    }
}

JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TextNative_00024TextColorJNI_nativeRenderTextWithGradient(JNIEnv* env, jclass clazz,
                                                                   jlong nativePtr, jfloatArray mvpMatrix,
                                                                   jfloat mixFactor) {
    NativeRenderer* renderer = reinterpret_cast<NativeRenderer*>(nativePtr);
    if (renderer) {
        jfloat* matrix = env->GetFloatArrayElements(mvpMatrix, NULL);
        renderer->renderText(matrix, mixFactor);
        env->ReleaseFloatArrayElements(mvpMatrix, matrix, JNI_ABORT);
    } else {
        LOGE("Renderer is null in nativeRenderTextWithGradient");
    }
}

JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_TextNative_00024TextColorJNI_nativeRenderBorder(JNIEnv* env, jclass clazz,
                                                                   jlong nativePtr, jfloatArray mvpMatrix,
                                                                   jfloat mixFactor) {
    NativeRenderer* renderer = reinterpret_cast<NativeRenderer*>(nativePtr);
    if (renderer) {
        jfloat* matrix = env->GetFloatArrayElements(mvpMatrix, NULL);
        renderer->renderBorder(matrix, mixFactor);
        env->ReleaseFloatArrayElements(mvpMatrix, matrix, JNI_ABORT);
    } else {
        LOGE("Renderer is null in nativeRenderBorder");
    }
}

JNIEXPORT jboolean JNICALL
Java_com_example_xposedfloatingwindow_TextNative_00024TextColorJNI_nativeInitShaders(JNIEnv* env, jclass clazz, jlong nativePtr) {
    // 着色器在构造函数中已经初始化
    return JNI_TRUE;
}

} // extern "C"