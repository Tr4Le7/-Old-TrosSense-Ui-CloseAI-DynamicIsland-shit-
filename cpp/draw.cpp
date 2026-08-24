#include <jni.h>
#include <android/log.h>
#include <android/native_window.h>
#include <EGL/egl.h>
#include <GLES2/gl2.h>
#include <string>
#include <map>
#include <vector>

#define LOG_TAG "TextRenderer"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

// 文字渲染参数结构体
struct TextParams {
    std::string text;
    float color[4];
    int textSize;
    bool needsUpdate;
};

// 全局存储文字参数
static std::map<long, TextParams> textParamsMap;

// 顶点着色器
const char* vertexShaderSource = R"(
    attribute vec4 aPosition;
    attribute vec2 aTexCoord;
    varying vec2 vTexCoord;
    void main() {
        gl_Position = aPosition;
        vTexCoord = aTexCoord;
    }
)";

// 片段着色器 - 文字渲染
const char* fragmentShaderSource = R"(
    precision mediump float;
    varying vec2 vTexCoord;
    uniform vec4 uTextColor;
    
    void main() {
        // 简单的文字效果 - 在实际应用中这里应该使用字体纹理
        vec2 center = vec2(0.5, 0.5);
        float distance = length(vTexCoord - center);
        
        // 创建圆形文字效果
        if (distance < 0.4) {
            gl_FragColor = uTextColor;
        } else {
            discard;
        }
    }
)";

// 编译着色器
GLuint compileShader2(GLenum type, const char* source) {
    GLuint shader = glCreateShader(type);
    glShaderSource(shader, 1, &source, nullptr);
    glcompileShader2(shader);
    
    GLint success;
    glGetShaderiv(shader, GL_COMPILE_STATUS, &success);
    if (!success) {
        GLchar infoLog[512];
        glGetShaderInfoLog(shader, 512, nullptr, infoLog);
        LOGE("Shader compilation failed: %s", infoLog);
        return 0;
    }
    return shader;
}

// 创建着色器程序
GLuint createShaderProgram() {
    GLuint vertexShader = compileShader2(GL_VERTEX_SHADER, vertexShaderSource);
    GLuint fragmentShader = compileShader2(GL_FRAGMENT_SHADER, fragmentShaderSource);
    
    if (vertexShader == 0 || fragmentShader == 0) {
        return 0;
    }
    
    GLuint program = glCreateProgram();
    glAttachShader(program, vertexShader);
    glAttachShader(program, fragmentShader);
    glLinkProgram(program);
    
    GLint success;
    glGetProgramiv(program, GL_LINK_STATUS, &success);
    if (!success) {
        GLchar infoLog[512];
        glGetProgramInfoLog(program, 512, nullptr, infoLog);
        LOGE("Program linking failed: %s", infoLog);
        return 0;
    }
    
    glDeleteShader(vertexShader);
    glDeleteShader(fragmentShader);
    
    return program;
}

// 设置文字参数
extern "C"
JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_UiColorModule_00024TextRenderer_nativeSetupTextParams(
    JNIEnv *env, jobject thiz, jlong native_ptr, jstring text, jfloatArray color, jint text_size) {
    
    const char* textStr = env->GetStringUTFChars(text, nullptr);
    jfloat* colorArray = env->GetFloatArrayElements(color, nullptr);
    
    TextParams params;
    params.text = textStr;
    params.color[0] = colorArray[0];
    params.color[1] = colorArray[1];
    params.color[2] = colorArray[2];
    params.color[3] = colorArray[3];
    params.textSize = text_size;
    params.needsUpdate = true;
    
    textParamsMap[native_ptr] = params;
    
    env->ReleaseStringUTFChars(text, textStr);
    env->ReleaseFloatArrayElements(color, colorArray, 0);
    
    LOGI("Text params set: %s, color: %.2f,%.2f,%.2f,%.2f, size: %d", 
         params.text.c_str(), params.color[0], params.color[1], 
         params.color[2], params.color[3], params.textSize);
}

// 更新文字
extern "C"
JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_UiColorModule_00024TextRenderer_nativeUpdateText(
    JNIEnv *env, jobject thiz, jlong native_ptr, jstring text) {
    
    auto it = textParamsMap.find(native_ptr);
    if (it != textParamsMap.end()) {
        const char* textStr = env->GetStringUTFChars(text, nullptr);
        it->second.text = textStr;
        it->second.needsUpdate = true;
        env->ReleaseStringUTFChars(text, textStr);
        LOGI("Text updated: %s", it->second.text.c_str());
    }
}

// 更新颜色
extern "C"
JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_UiColorModule_00024TextRenderer_nativeUpdateColor(
    JNIEnv *env, jobject thiz, jlong native_ptr, jfloatArray color) {
    
    auto it = textParamsMap.find(native_ptr);
    if (it != textParamsMap.end()) {
        jfloat* colorArray = env->GetFloatArrayElements(color, nullptr);
        it->second.color[0] = colorArray[0];
        it->second.color[1] = colorArray[1];
        it->second.color[2] = colorArray[2];
        it->second.color[3] = colorArray[3];
        it->second.needsUpdate = true;
        env->ReleaseFloatArrayElements(color, colorArray, 0);
        LOGI("Color updated: %.2f,%.2f,%.2f,%.2f", 
             it->second.color[0], it->second.color[1], 
             it->second.color[2], it->second.color[3]);
    }
}

// 文字渲染循环
void renderText(long nativePtr, int width, int height) {
    auto it = textParamsMap.find(nativePtr);
    if (it == textParamsMap.end()) {
        return;
    }
    
    TextParams& params = it->second;
    
    // 设置视口
    glViewport(0, 0, width, height);
    
    // 清屏为透明
    glClearColor(0.0f, 0.0f, 0.0f, 0.0f);
    glClear(GL_COLOR_BUFFER_BIT);
    
    // 使用文字渲染程序
    static GLuint program = 0;
    if (program == 0) {
        program = createShaderProgram();
        if (program == 0) {
            LOGE("Failed to create shader program");
            return;
        }
    }
    glUseProgram(program);
    
    // 设置颜色
    GLuint colorLoc = glGetUniformLocation(program, "uTextColor");
    glUniform4f(colorLoc, params.color[0], params.color[1], params.color[2], params.color[3]);
    
    // 顶点数据 - 覆盖整个表面
    float vertices[] = {
        -1.0f, -1.0f, 0.0f, 0.0f, 0.0f,  // 左下
         1.0f, -1.0f, 0.0f, 1.0f, 0.0f,  // 右下
        -1.0f,  1.0f, 0.0f, 0.0f, 1.0f,  // 左上
         1.0f,  1.0f, 0.0f, 1.0f, 1.0f   // 右上
    };
    
    GLuint vbo;
    glGenBuffers(1, &vbo);
    glBindBuffer(GL_ARRAY_BUFFER, vbo);
    glBufferData(GL_ARRAY_BUFFER, sizeof(vertices), vertices, GL_STATIC_DRAW);
    
    // 设置顶点属性
    GLuint positionLoc = glGetAttribLocation(program, "aPosition");
    GLuint texCoordLoc = glGetAttribLocation(program, "aTexCoord");
    
    glEnableVertexAttribArray(positionLoc);
    glVertexAttribPointer(positionLoc, 3, GL_FLOAT, GL_FALSE, 5 * sizeof(float), (void*)0);
    
    glEnableVertexAttribArray(texCoordLoc);
    glVertexAttribPointer(texCoordLoc, 2, GL_FLOAT, GL_FALSE, 5 * sizeof(float), (void*)(3 * sizeof(float)));
    
    // 绘制
    glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    
    // 清理
    glDisableVertexAttribArray(positionLoc);
    glDisableVertexAttribArray(texCoordLoc);
    glDeleteBuffers(1, &vbo);
    
    // 标记为已更新
    params.needsUpdate = false;
}

// 主渲染循环 - 这个函数需要从您的现有渲染器中调用
extern "C"
JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_UiColorModule_00024NativeRenderer_nativeStartRendering1(
    JNIEnv *env, jobject thiz, jlong native_ptr) {
    
    // 这里需要集成到您现有的 EGL 设置和渲染循环中
    // 假设您已经有 EGL 上下文设置
    
    LOGI("Starting text rendering for native_ptr: %ld", native_ptr);
    
    // 在实际实现中，这里应该是一个循环
    // 但为了简化，我们假设渲染是在外部控制的
}

// 清理资源
extern "C"
JNIEXPORT void JNICALL
Java_com_example_xposedfloatingwindow_UiColorModule_00024NativeRenderer_nativeStopRendering1(
    JNIEnv *env, jobject thiz, jlong native_ptr) {
    
    auto it = textParamsMap.find(native_ptr);
    if (it != textParamsMap.end()) {
        textParamsMap.erase(it);
        LOGI("Stopped text rendering for native_ptr: %ld", native_ptr);
    }
}