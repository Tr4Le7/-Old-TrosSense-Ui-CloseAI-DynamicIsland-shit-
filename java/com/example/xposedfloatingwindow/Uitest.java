package com.example.xposedfloatingwindow;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.graphics.Typeface;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES30;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * OpenGL ES 3.0 + EGL14 实现的悬浮窗UI，颜色默认浅蓝色，无动画
 * 添加了完整的错误处理和生命周期管理
 */
public class Uitest {
    private static final String TAG = "Uitest";
    private static Uitest instance; // 单例模式防止空指针

    // 尺寸常量（DP）
    private static final int UI_WIDTH_DP = 500;
    private static final int DRAG_AREA_HEIGHT_DP = 90;
    private static final int MAIN_CONTAINER_HEIGHT_DP = 800;
    private static final int FUNCTION_ITEM_HEIGHT_DP = 80;
    private static final int SWITCH_WIDTH_DP = 450;
    private static final int EXPAND_WIDTH_DP = 50;
    private static final int BORDER_WIDTH_DP = 10;

    // 文字大小（SP）
    private static final int DRAG_TEXT_SIZE_SP = 16;
    private static final int FUNCTION_TEXT_SIZE_SP = 13;
    private static final int ICON_TEXT_SIZE_SP = 16;

    // 颜色（浅蓝色系）
    private static final int COLOR_BG_DARK = 0xFF87CEEB;      // 天蓝色背景
    private static final int COLOR_DRAG_AREA = 0xFF4169E1;    // 皇家蓝
    private static final int COLOR_TEXT_DARK = 0xFF333333;    // 深色文字
    private static final int COLOR_TEXT_LIGHT = 0xFFFFFFFF;   // 白色文字（选中）
    private static final int COLOR_BORDER = 0xFF0000CD;       // 中蓝色边框

    // 预计算像素值
    private int borderWidthPx;
    private int uiWidthPx;
    private int dragAreaHeightPx;
    private int mainContainerHeightPx;
    private int functionItemHeightPx;
    private int switchWidthPx;
    private int expandWidthPx;
    private float displayDensity;
    private int dragTextSizePx;
    private int functionTextSizePx;
    private int iconTextSizePx;

    private Activity activity;
    private TextureView textureView;
    private final AtomicBoolean isShowing = new AtomicBoolean(false);
    private final AtomicBoolean isInitialized = new AtomicBoolean(false);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // EGL14 相关对象
    private EGLDisplay eglDisplay = EGL14.EGL_NO_DISPLAY;
    private EGLContext eglContext = EGL14.EGL_NO_CONTEXT;
    private EGLSurface eglSurface = EGL14.EGL_NO_SURFACE;
    private Surface wrapperSurface;

    // OpenGL 程序相关
    private int program = -1;
    private int positionHandle = -1;
    private int texCoordHandle = -1;
    private int textureHandle = -1;
    private int colorHandle = -1;
    private int matrixHandle = -1;
    private final float[] projectionMatrix = new float[16];
    private int viewWidth = 1, viewHeight = 1;

    // 纹理缓存
    private Map<String, Integer> textureCache = new HashMap<>();

    // UI状态
    private String[] functionNames = {"AutoClip", "ChestAura", "Scaffold"};
    private Map<String, Boolean> functionStates = new HashMap<>();

    // 获取单例实例
    public static synchronized Uitest getInstance(Activity activity) {
        if (instance == null) {
            instance = new Uitest(activity);
        } else {
            instance.updateActivity(activity);
        }
        return instance;
    }

    private Uitest(Activity activity) {
        this.activity = activity;
        calculatePixelValues();
        for (String name : functionNames) {
            functionStates.put(name, false);
        }
        initTextureView();
        isInitialized.set(true);
        Log.d(TAG, "Uitest initialized");
    }

    private void updateActivity(Activity activity) {
        this.activity = activity;
    }

    private void calculatePixelValues() {
        if (activity == null) {
            Log.e(TAG, "Activity is null in calculatePixelValues");
            return;
        }
        try {
            DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
            displayDensity = metrics.density;
            float scale = 0.8f; // 整体缩放

            borderWidthPx = (int) (BORDER_WIDTH_DP * displayDensity * scale / 3);
            uiWidthPx = (int) (UI_WIDTH_DP * displayDensity * scale / 3);
            dragAreaHeightPx = (int) (DRAG_AREA_HEIGHT_DP * displayDensity * scale / 3);
            mainContainerHeightPx = (int) (MAIN_CONTAINER_HEIGHT_DP * displayDensity * scale / 3);
            functionItemHeightPx = (int) (FUNCTION_ITEM_HEIGHT_DP * displayDensity * scale / 3);
            switchWidthPx = (int) (SWITCH_WIDTH_DP * displayDensity * scale / 3);
            expandWidthPx = (int) (EXPAND_WIDTH_DP * displayDensity * scale / 3);

            dragTextSizePx = (int) (DRAG_TEXT_SIZE_SP * displayDensity);
            functionTextSizePx = (int) (FUNCTION_TEXT_SIZE_SP * displayDensity);
            iconTextSizePx = (int) (ICON_TEXT_SIZE_SP * displayDensity);
            
            Log.d(TAG, "Pixel values calculated: " + uiWidthPx + "x" + mainContainerHeightPx);
        } catch (Exception e) {
            Log.e(TAG, "Error calculating pixel values: " + e.getMessage(), e);
        }
    }

    private void initTextureView() {
        if (activity == null) {
            Log.e(TAG, "Activity is null in initTextureView");
            return;
        }
        
        try {
            textureView = new TextureView(activity);
            textureView.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
                @Override
                public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
                    Log.d(TAG, "SurfaceTexture available: " + width + "x" + height);
                    viewWidth = width;
                    viewHeight = height;
                    initGL(surface);
                    createTextures();
                    drawFrame();
                }

                @Override
                public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {
                    Log.d(TAG, "SurfaceTexture size changed: " + width + "x" + height);
                    viewWidth = width;
                    viewHeight = height;
                    if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                        GLES30.glViewport(0, 0, width, height);
                        Matrix.orthoM(projectionMatrix, 0, 0, width, height, 0, -1, 1);
                        drawFrame();
                    }
                }

                @Override
                public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
                    Log.d(TAG, "SurfaceTexture destroyed");
                    destroyGL();
                    return true;
                }

                @Override
                public void onSurfaceTextureUpdated(SurfaceTexture surface) {
                }
            });

            // 触摸监听实现拖拽和点击
            textureView.setOnTouchListener(new View.OnTouchListener() {
                private float lastX, lastY;
                private float downX, downY;
                private boolean isDragging = false;

                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    switch (event.getAction()) {
                        case MotionEvent.ACTION_DOWN:
                            downX = event.getX();
                            downY = event.getY();
                            lastX = downX;
                            lastY = downY;
                            isDragging = false;
                            return true;
                        case MotionEvent.ACTION_MOVE:
                            float dx = event.getX() - lastX;
                            float dy = event.getY() - lastY;
                            if (!isDragging && (Math.abs(event.getX() - downX) > 10 || Math.abs(event.getY() - downY) > 10)) {
                                isDragging = true;
                            }
                            if (isDragging) {
                                FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) textureView.getLayoutParams();
                                if (params != null) {
                                    params.leftMargin += dx;
                                    params.topMargin += dy;
                                    textureView.setLayoutParams(params);
                                }
                            }
                            lastX = event.getX();
                            lastY = event.getY();
                            return true;
                        case MotionEvent.ACTION_UP:
                            if (!isDragging && Math.abs(event.getX() - downX) < 10 && Math.abs(event.getY() - downY) < 10) {
                                handleClick((int) downX, (int) downY);
                            }
                            return true;
                    }
                    return false;
                }
            });
            
            Log.d(TAG, "TextureView initialized");
        } catch (Exception e) {
            Log.e(TAG, "Error initializing TextureView: " + e.getMessage(), e);
        }
    }

    private void handleClick(int x, int y) {
        try {
            // 点击拖拽区域：切换所有功能项状态
            if (y < dragAreaHeightPx + borderWidthPx) {
                for (String name : functionNames) {
                    boolean newState = !functionStates.get(name);
                    functionStates.put(name, newState);
                }
                drawFrame();
                return;
            }

            // 判断点击功能项
            int itemTop = dragAreaHeightPx + borderWidthPx;
            for (String name : functionNames) {
                int itemBottom = itemTop + functionItemHeightPx;
                if (y >= itemTop && y < itemBottom) {
                    if (x < borderWidthPx + switchWidthPx) {
                        // 开关区域
                        boolean newState = !functionStates.get(name);
                        functionStates.put(name, newState);
                        drawFrame();
                    } else if (x < borderWidthPx + switchWidthPx + expandWidthPx) {
                        Log.d(TAG, "点击展开 " + name);
                    }
                    break;
                }
                itemTop = itemBottom;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error handling click: " + e.getMessage(), e);
        }
    }

    private void initGL(SurfaceTexture surfaceTexture) {
        try {
            // 获取默认显示设备
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
            if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
                throw new RuntimeException("eglGetDisplay failed");
            }

            // 初始化 EGL
            int[] version = new int[2];
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
                throw new RuntimeException("eglInitialize failed");
            }

            // 配置 EGL 属性
            int[] configAttribs = {
                    EGL14.EGL_RED_SIZE, 8,
                    EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_ALPHA_SIZE, 8,
                    EGL14.EGL_DEPTH_SIZE, 16,
                    EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_NONE
            };

            EGLConfig[] configs = new EGLConfig[1];
            int[] numConfigs = new int[1];
            if (!EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0)) {
                throw new RuntimeException("eglChooseConfig failed");
            }
            EGLConfig eglConfig = configs[0];

            // 创建上下文（指定 ES 3.0）
            int[] contextAttribs = {
                    EGL14.EGL_CONTEXT_CLIENT_VERSION, 3,
                    EGL14.EGL_NONE
            };
            eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, contextAttribs, 0);
            if (eglContext == EGL14.EGL_NO_CONTEXT) {
                throw new RuntimeException("eglCreateContext failed");
            }

            // 创建 Surface
            wrapperSurface = new Surface(surfaceTexture);
            int[] surfaceAttribs = { EGL14.EGL_NONE };
            eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, eglConfig, wrapperSurface, surfaceAttribs, 0);
            if (eglSurface == EGL14.EGL_NO_SURFACE) {
                throw new RuntimeException("eglCreateWindowSurface failed");
            }

            // 绑定当前上下文和表面
            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                throw new RuntimeException("eglMakeCurrent failed");
            }

            // 初始化 OpenGL 状态
            GLES30.glViewport(0, 0, viewWidth, viewHeight);
            Matrix.orthoM(projectionMatrix, 0, 0, viewWidth, viewHeight, 0, -1, 1);

            initShaders();
            Log.d(TAG, "GL initialized successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error initializing GL: " + e.getMessage(), e);
        }
    }

    private void initShaders() {
        try {
            String vertexShaderCode =
                    "#version 300 es\n" +
                    "uniform mat4 uMVPMatrix;\n" +
                    "in vec4 aPosition;\n" +
                    "in vec2 aTexCoord;\n" +
                    "out vec2 vTexCoord;\n" +
                    "void main() {\n" +
                    "  gl_Position = uMVPMatrix * aPosition;\n" +
                    "  vTexCoord = aTexCoord;\n" +
                    "}";

            String fragmentShaderCode =
                    "#version 300 es\n" +
                    "precision mediump float;\n" +
                    "in vec2 vTexCoord;\n" +
                    "uniform sampler2D uTexture;\n" +
                    "uniform vec4 uColor;\n" +
                    "out vec4 fragColor;\n" +
                    "void main() {\n" +
                    "  vec4 texColor = texture(uTexture, vTexCoord);\n" +
                    "  fragColor = texColor * uColor;\n" +
                    "}";

            int vertexShader = loadShader(GLES30.GL_VERTEX_SHADER, vertexShaderCode);
            int fragmentShader = loadShader(GLES30.GL_FRAGMENT_SHADER, fragmentShaderCode);

            program = GLES30.glCreateProgram();
            GLES30.glAttachShader(program, vertexShader);
            GLES30.glAttachShader(program, fragmentShader);
            GLES30.glLinkProgram(program);

            int[] linkStatus = new int[1];
            GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, linkStatus, 0);
            if (linkStatus[0] == 0) {
                String log = GLES30.glGetProgramInfoLog(program);
                Log.e(TAG, "Program link error: " + log);
                return;
            }

            positionHandle = GLES30.glGetAttribLocation(program, "aPosition");
            texCoordHandle = GLES30.glGetAttribLocation(program, "aTexCoord");
            textureHandle = GLES30.glGetUniformLocation(program, "uTexture");
            colorHandle = GLES30.glGetUniformLocation(program, "uColor");
            matrixHandle = GLES30.glGetUniformLocation(program, "uMVPMatrix");
            
            Log.d(TAG, "Shaders initialized successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error initializing shaders: " + e.getMessage(), e);
        }
    }

    private int loadShader(int type, String shaderCode) {
        int shader = GLES30.glCreateShader(type);
        GLES30.glShaderSource(shader, shaderCode);
        GLES30.glCompileShader(shader);
        int[] compileStatus = new int[1];
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compileStatus, 0);
        if (compileStatus[0] == 0) {
            String log = GLES30.glGetShaderInfoLog(shader);
            Log.e(TAG, "Shader compile error: " + log);
        }
        return shader;
    }

    private void createTextures() {
        try {
            createTextTexture("World ", dragTextSizePx, COLOR_TEXT_DARK, "drag_text");
            createTextTexture("a", iconTextSizePx, COLOR_TEXT_DARK, "drag_icon");
            for (String name : functionNames) {
                createTextTexture(name, functionTextSizePx, Color.WHITE, "func_" + name);
            }
            createTextTexture(">", iconTextSizePx, Color.WHITE, "arrow");
            Log.d(TAG, "Textures created successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error creating textures: " + e.getMessage(), e);
        }
    }

    private void createTextTexture(String text, float textSizePx, int color, String cacheKey) {
        if (activity == null) return;
        
        try {
            TextView tv = new TextView(activity);
            tv.setText(text);
            tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, textSizePx);
            tv.setTextColor(color);
            tv.setTypeface(Typeface.DEFAULT);
            tv.setDrawingCacheEnabled(true);
            tv.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            tv.layout(0, 0, tv.getMeasuredWidth(), tv.getMeasuredHeight());
            tv.buildDrawingCache();
            Bitmap bitmap = tv.getDrawingCache();
            if (bitmap == null) {
                Log.e(TAG, "Failed to get drawing cache for text: " + text);
                return;
            }
            Bitmap argbBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, false);
            tv.destroyDrawingCache();

            int[] textureId = new int[1];
            GLES30.glGenTextures(1, textureId, 0);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId[0]);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, argbBitmap, 0);
            textureCache.put(cacheKey, textureId[0]);
            argbBitmap.recycle();
        } catch (Exception e) {
            Log.e(TAG, "Error creating text texture: " + e.getMessage(), e);
        }
    }

    private void drawFrame() {
        if (eglDisplay == EGL14.EGL_NO_DISPLAY || eglSurface == EGL14.EGL_NO_SURFACE || program == -1) {
            return;
        }

        try {
            GLES30.glClearColor(0, 0, 0, 0);
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);

            GLES30.glUseProgram(program);
            GLES30.glUniformMatrix4fv(matrixHandle, 1, false, projectionMatrix, 0);

            // 绘制外部边框
            drawRect(0, 0, uiWidthPx + 2 * borderWidthPx, mainContainerHeightPx + 2 * borderWidthPx, COLOR_BORDER);

            // 绘制内部背景
            drawRect(borderWidthPx, borderWidthPx, uiWidthPx + borderWidthPx, mainContainerHeightPx + borderWidthPx, COLOR_BG_DARK);

            // 绘制拖拽区域
            int dragTop = borderWidthPx;
            int dragBottom = dragTop + dragAreaHeightPx;
            drawRect(borderWidthPx, dragTop, uiWidthPx + borderWidthPx, dragBottom, COLOR_DRAG_AREA);

            // 绘制拖拽文字
            Integer dragTextTex = textureCache.get("drag_text");
            Integer dragIconTex = textureCache.get("drag_icon");
            if (dragTextTex != null && dragIconTex != null) {
                int textX = borderWidthPx + 20;
                int textY = dragTop + (dragAreaHeightPx - dragTextSizePx) / 2;
                drawText(textX, textY, dragTextTex, dragTextSizePx, 80, COLOR_TEXT_DARK);
                int iconX = textX + 100;
                drawText(iconX, textY, dragIconTex, iconTextSizePx, 30, COLOR_TEXT_DARK);
            }

            // 绘制功能项
            int itemTop = dragBottom;
            Integer arrowTex = textureCache.get("arrow");
            for (String name : functionNames) {
                int itemBottom = itemTop + functionItemHeightPx;
                boolean selected = functionStates.get(name);
                int bgColor = selected ? COLOR_DRAG_AREA : COLOR_BG_DARK;
                drawRect(borderWidthPx, itemTop, uiWidthPx + borderWidthPx, itemBottom, bgColor);

                Integer funcTex = textureCache.get("func_" + name);
                if (funcTex != null) {
                    int textX = borderWidthPx + 20;
                    int textY = itemTop + (functionItemHeightPx - functionTextSizePx) / 2;
                    int textColor = selected ? COLOR_TEXT_LIGHT : COLOR_TEXT_DARK;
                    drawText(textX, textY, funcTex, functionTextSizePx, 120, textColor);
                }

                if (arrowTex != null) {
                    int arrowX = borderWidthPx + switchWidthPx + (expandWidthPx - iconTextSizePx) / 2;
                    int arrowY = itemTop + (functionItemHeightPx - iconTextSizePx) / 2;
                    int arrowColor = selected ? COLOR_TEXT_LIGHT : COLOR_TEXT_DARK;
                    drawText(arrowX, arrowY, arrowTex, iconTextSizePx, 30, arrowColor);
                }

                itemTop = itemBottom;
            }

            EGL14.eglSwapBuffers(eglDisplay, eglSurface);
        } catch (Exception e) {
            Log.e(TAG, "Error drawing frame: " + e.getMessage(), e);
        }
    }

    private void drawRect(float left, float top, float right, float bottom, int color) {
        if (positionHandle == -1) return;
        
        try {
            float[] vertices = {
                    left, top, 0,
                    right, top, 0,
                    left, bottom, 0,
                    right, bottom, 0
            };
            ByteBuffer vbb = ByteBuffer.allocateDirect(vertices.length * 4);
            vbb.order(ByteOrder.nativeOrder());
            FloatBuffer vertexBuf = vbb.asFloatBuffer();
            vertexBuf.put(vertices);
            vertexBuf.position(0);

            GLES30.glEnableVertexAttribArray(positionHandle);
            GLES30.glVertexAttribPointer(positionHandle, 3, GLES30.GL_FLOAT, false, 0, vertexBuf);

            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0);
            float r = ((color >> 16) & 0xFF) / 255f;
            float g = ((color >> 8) & 0xFF) / 255f;
            float b = (color & 0xFF) / 255f;
            float a = ((color >> 24) & 0xFF) / 255f;
            GLES30.glUniform4f(colorHandle, r, g, b, a);

            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4);
            GLES30.glDisableVertexAttribArray(positionHandle);
        } catch (Exception e) {
            Log.e(TAG, "Error drawing rect: " + e.getMessage(), e);
        }
    }

    private void drawText(float x, float y, int textureId, float textHeight, float textWidth, int color) {
        if (positionHandle == -1 || texCoordHandle == -1) return;
        
        try {
            float left = x;
            float top = y;
            float right = x + textWidth;
            float bottom = y + textHeight;

            float[] vertices = {
                    left, top, 0,
                    right, top, 0,
                    left, bottom, 0,
                    right, bottom, 0
            };
            float[] texCoords = {
                    0, 0,
                    1, 0,
                    0, 1,
                    1, 1
            };

            ByteBuffer vbb = ByteBuffer.allocateDirect(vertices.length * 4);
            vbb.order(ByteOrder.nativeOrder());
            FloatBuffer vertexBuf = vbb.asFloatBuffer();
            vertexBuf.put(vertices);
            vertexBuf.position(0);

            ByteBuffer tbb = ByteBuffer.allocateDirect(texCoords.length * 4);
            tbb.order(ByteOrder.nativeOrder());
            FloatBuffer texBuf = tbb.asFloatBuffer();
            texBuf.put(texCoords);
            texBuf.position(0);

            GLES30.glEnableVertexAttribArray(positionHandle);
            GLES30.glVertexAttribPointer(positionHandle, 3, GLES30.GL_FLOAT, false, 0, vertexBuf);

            GLES30.glEnableVertexAttribArray(texCoordHandle);
            GLES30.glVertexAttribPointer(texCoordHandle, 2, GLES30.GL_FLOAT, false, 0, texBuf);

            GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId);
            GLES30.glUniform1i(textureHandle, 0);

            float r = ((color >> 16) & 0xFF) / 255f;
            float g = ((color >> 8) & 0xFF) / 255f;
            float b = (color & 0xFF) / 255f;
            float a = ((color >> 24) & 0xFF) / 255f;
            GLES30.glUniform4f(colorHandle, r, g, b, a);

            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4);

            GLES30.glDisableVertexAttribArray(positionHandle);
            GLES30.glDisableVertexAttribArray(texCoordHandle);
        } catch (Exception e) {
            Log.e(TAG, "Error drawing text: " + e.getMessage(), e);
        }
    }

    private void destroyGL() {
        try {
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
                if (eglSurface != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(eglDisplay, eglSurface);
                    eglSurface = EGL14.EGL_NO_SURFACE;
                }
                if (eglContext != EGL14.EGL_NO_CONTEXT) {
                    EGL14.eglDestroyContext(eglDisplay, eglContext);
                    eglContext = EGL14.EGL_NO_CONTEXT;
                }
                EGL14.eglTerminate(eglDisplay);
                eglDisplay = EGL14.EGL_NO_DISPLAY;
            }
            if (wrapperSurface != null) {
                wrapperSurface.release();
                wrapperSurface = null;
            }
            Log.d(TAG, "GL destroyed successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error destroying GL: " + e.getMessage(), e);
        }
    }

    /**
     * 显示悬浮窗（添加到 Activity 的根布局）
     */
    public void show() {
        if (!isInitialized.get() || activity == null || textureView == null) {
            Log.e(TAG, "Cannot show: not properly initialized");
            return;
        }
        
        if (isShowing.get()) {
            Log.d(TAG, "Already showing");
            return;
        }
        
        mainHandler.post(() -> {
            try {
                FrameLayout root = activity.findViewById(android.R.id.content);
                if (root == null) {
                    Log.e(TAG, "Root view not found");
                    return;
                }
                
                if (textureView.getParent() != null) {
                    ((ViewGroup) textureView.getParent()).removeView(textureView);
                }
                
                FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                        uiWidthPx + 2 * borderWidthPx,
                        mainContainerHeightPx + 2 * borderWidthPx);
                params.leftMargin = 200;
                params.topMargin = 200;
                root.addView(textureView, params);
                isShowing.set(true);
                Log.d(TAG, "Uitest shown");
            } catch (Exception e) {
                Log.e(TAG, "Error showing Uitest: " + e.getMessage(), e);
            }
        });
    }

    public void hide() {
        if (!isShowing.get()) {
            Log.d(TAG, "Already hidden");
            return;
        }
        
        mainHandler.post(() -> {
            try {
                if (textureView != null && textureView.getParent() != null) {
                    ((ViewGroup) textureView.getParent()).removeView(textureView);
                }
                isShowing.set(false);
                Log.d(TAG, "Uitest hidden");
            } catch (Exception e) {
                Log.e(TAG, "Error hiding Uitest: " + e.getMessage(), e);
            }
        });
    }

    public boolean isShowing() {
        return isShowing.get();
    }

    public void destroy() {
        Log.d(TAG, "Destroying Uitest");
        hide();
        
        // 释放纹理
        for (Integer texId : textureCache.values()) {
            try {
                GLES30.glDeleteTextures(1, new int[]{texId}, 0);
            } catch (Exception e) {
                Log.e(TAG, "Error deleting texture: " + e.getMessage(), e);
            }
        }
        textureCache.clear();
        
        destroyGL();
        
        if (instance == this) {
            instance = null;
        }
        
        isInitialized.set(false);
        Log.d(TAG, "Uitest destroyed");
    }
}