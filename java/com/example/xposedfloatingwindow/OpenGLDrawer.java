// OpenGLDrawer.java
package com.example.xposedfloatingwindow;

import android.app.Activity;
import android.content.Context;
import android.graphics.PixelFormat;
import android.opengl.GLSurfaceView;
import android.view.Gravity;
import android.view.WindowManager;
import android.util.Log;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class OpenGLDrawer {
    private static final String TAG = "MatrixHook";
    
    private static OpenGLDrawer instance;
    private Activity activity;
    private WindowManager windowManager;
    private GLSurfaceView glSurfaceView;
    private WindowManager.LayoutParams layoutParams;
    private boolean isShowing = false;
    private boolean isInitialized = false;
    
    static {
        // 加载native库
        try {
            System.loadLibrary("libajarAI");
            Log.d(TAG, "✅ Native库加载成功: libajarAI.so");
        } catch (UnsatisfiedLinkError e) {
            Log.e(TAG, "❌ Native库加载失败: " + e.getMessage(), e);
        } catch (Exception e) {
            Log.e(TAG, "❌ Native库加载异常: " + e.getMessage(), e);
        }
    }
    
    // Native方法声明 - 只保留必要的函数
    public native void nativeSurfaceCreated();
    public native void nativeSurfaceChanged(int width, int height);
    public native void nativeDrawFrame();
    public native void nativeCleanup();
    public native void starthook();
    
    private OpenGLDrawer(Activity activity) {
        Log.d(TAG, "🔧 开始创建OpenGLDrawer实例");
        this.activity = activity;
        try {
            this.windowManager = (WindowManager) activity.getSystemService(Context.WINDOW_SERVICE);
            Log.d(TAG, "✅ WindowManager获取成功");
        } catch (Exception e) {
            Log.e(TAG, "❌ WindowManager获取失败: " + e.getMessage(), e);
        }
        init();
    }
    
    /**
     * 初始化单例
     */
    public static void initialize(Activity activity) {
        Log.d(TAG, "🚀 开始初始化OpenGLDrawer");
        if (activity == null) {
            Log.e(TAG, "❌ Activity为null，初始化失败");
            return;
        }
        
        if (instance == null) {
            instance = new OpenGLDrawer(activity);
            instance.isInitialized = true;
            Log.d(TAG, "✅ OpenGLDrawer初始化完成");
        } else {
            Log.d(TAG, "⚠️ OpenGLDrawer已经初始化过");
        }
    }
    
    /**
     * 获取实例（静态方法）
     */
    public static OpenGLDrawer getInstance() {
        if (instance == null) {
            Log.e(TAG, "❌ OpenGLDrawer未初始化");
            throw new IllegalStateException("OpenGLDrawer未初始化，请先调用initialize()");
        }
        if (!instance.isInitialized) {
            Log.e(TAG, "❌ OpenGLDrawer初始化未完成");
            throw new IllegalStateException("OpenGLDrawer初始化未完成");
        }
        return instance;
    }
    
    private void init() {
        Log.d(TAG, "🔧 开始初始化GLSurfaceView");
        try {
            // 创建GLSurfaceView
            glSurfaceView = new GLSurfaceView(activity) {
                private GLRenderer renderer;
                
                {
                    Log.d(TAG, "🔧 GLSurfaceView构造函数开始");
                    try {
                        // 设置OpenGL ES 3.2上下文
                        setEGLContextClientVersion(3);
                        Log.d(TAG, "✅ 设置EGLContextClientVersion: 3");
                        
                        setEGLConfigChooser(8, 8, 8, 8, 0, 0);
                        Log.d(TAG, "✅ 设置EGLConfigChooser");
                        
                        // 创建渲染器
                        renderer = new GLRenderer();
                        setRenderer(renderer);
                        Log.d(TAG, "✅ 设置Renderer");
                        
                        // 设置为持续渲染模式
                        setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
                        Log.d(TAG, "✅ 设置渲染模式为持续渲染");
                        
                        // 设置透明背景
                        setZOrderOnTop(true);
                        getHolder().setFormat(PixelFormat.TRANSLUCENT);
                        Log.d(TAG, "✅ 设置透明背景");
                        
                        // 设置触摸事件穿透
                        setClickable(false);
                        setFocusable(false);
                        setFocusableInTouchMode(false);
                        Log.d(TAG, "✅ 设置触摸事件穿透");
                        
                        Log.d(TAG, "✅ GLSurfaceView初始化完成");
                    } catch (Exception e) {
                        Log.e(TAG, "❌ GLSurfaceView初始化失败: " + e.getMessage(), e);
                    }
                }
                
                @Override
                protected void onDetachedFromWindow() {
                    Log.d(TAG, "🔚 GLSurfaceView从窗口分离");
                    super.onDetachedFromWindow();
                    try {
                        nativeCleanup();
                        Log.d(TAG, "✅ Native资源清理完成");
                    } catch (Exception e) {
                        Log.e(TAG, "❌ Native资源清理失败: " + e.getMessage(), e);
                    }
                }
                
                @Override
                protected void onAttachedToWindow() {
                    Log.d(TAG, "🔗 GLSurfaceView附加到窗口");
                    super.onAttachedToWindow();
                }
                
                @Override
                public boolean onTouchEvent(android.view.MotionEvent event) {
                    // 传递触摸事件到底层
                    return false;
                }
            };
            
            Log.d(TAG, "✅ GLSurfaceView创建成功");
        } catch (Exception e) {
            Log.e(TAG, "❌ GLSurfaceView创建失败: " + e.getMessage(), e);
            return;
        }
        
        try {
            // 创建窗口参数 - 添加触摸事件穿透
            layoutParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN |
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS |
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE |
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT
            );
            
            layoutParams.gravity = Gravity.TOP | Gravity.START;
            layoutParams.x = 0;
            layoutParams.y = 0;
            Log.d(TAG, "✅ WindowManager.LayoutParams创建成功（支持触摸穿透）");
        } catch (Exception e) {
            Log.e(TAG, "❌ WindowManager.LayoutParams创建失败: " + e.getMessage(), e);
        }
        
        Log.d(TAG, "✅ OpenGLDrawer初始化完成");
    }
    
    /**
     * 开始绘制 - 静态方法
     */
    public static void start() {
        Log.d(TAG, "🎬 调用静态start()方法");
        try {
            OpenGLDrawer instance = getInstance();
            instance.startDrawing();
        } catch (Exception e) {
            Log.e(TAG, "❌ 静态start()方法执行失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 开始绘制 - 非静态方法
     */
    public void startDrawing() {
       starthook();
        Log.d(TAG, "🎬 开始绘制 - 检查状态");
        if (isShowing) {
            Log.d(TAG, "⚠️ OpenGL绘制已经启动，跳过");
            return;
        }
        
        if (activity == null) {
            Log.e(TAG, "❌ Activity为null，无法启动绘制");
            return;
        }
        
        if (windowManager == null) {
            Log.e(TAG, "❌ WindowManager为null，无法启动绘制");
            return;
        }
        
        if (glSurfaceView == null) {
            Log.e(TAG, "❌ GLSurfaceView为null，无法启动绘制");
            return;
        }
        
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Log.d(TAG, "🎬 在UI线程中启动绘制");
                try {
                    Log.d(TAG, "🔧 准备添加GLSurfaceView到WindowManager");
                    windowManager.addView(glSurfaceView, layoutParams);
                    isShowing = true;
                    Log.d(TAG, "✅ OpenGL绘制已启动 - 在世界坐标(2,60,2)处绘制红色圆形");
                } catch (Exception e) {
                    Log.e(TAG, "❌ 启动OpenGL绘制失败: " + e.getMessage(), e);
                }
            }
        });
    }
    
    /**
     * 停止绘制 - 静态方法
     */
    public static void stop() {
        Log.d(TAG, "🛑 调用静态stop()方法");
        try {
            OpenGLDrawer instance = getInstance();
            instance.stopDrawing();
        } catch (Exception e) {
            Log.e(TAG, "❌ 静态stop()方法执行失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 停止绘制 - 非静态方法
     */
    public void stopDrawing() {
        Log.d(TAG, "🛑 停止绘制 - 检查状态");
        if (!isShowing) {
            Log.d(TAG, "⚠️ OpenGL绘制未启动，无需停止");
            return;
        }
        
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Log.d(TAG, "🛑 在UI线程中停止绘制");
                try {
                    if (glSurfaceView.getParent() != null) {
                        Log.d(TAG, "🔧 准备从WindowManager移除GLSurfaceView");
                        windowManager.removeView(glSurfaceView);
                        Log.d(TAG, "✅ 从WindowManager移除GLSurfaceView成功");
                    } else {
                        Log.d(TAG, "⚠️ GLSurfaceView未附加到WindowManager");
                    }
                    isShowing = false;
                    
                    try {
                        nativeCleanup();
                        Log.d(TAG, "✅ Native资源清理完成");
                    } catch (Exception e) {
                        Log.e(TAG, "❌ Native资源清理失败: " + e.getMessage(), e);
                    }
                    
                    Log.d(TAG, "✅ OpenGL绘制已停止");
                } catch (Exception e) {
                    Log.e(TAG, "❌ 停止OpenGL绘制失败: " + e.getMessage(), e);
                }
            }
        });
    }
    
    /**
     * 是否正在显示
     */
    public boolean isShowing() {
        return isShowing;
    }
    
    /**
     * 清理资源
     */
    public void cleanup() {
        Log.d(TAG, "🧹 清理资源");
        stopDrawing();
        if (glSurfaceView != null) {
            glSurfaceView.onPause();
        }
        instance = null;
        isInitialized = false;
        Log.d(TAG, "✅ 资源清理完成");
    }
    
    /**
     * OpenGL渲染器内部类 - 简化版本
     */
    private class GLRenderer implements GLSurfaceView.Renderer {
        
        @Override
        public void onSurfaceCreated(GL10 gl, EGLConfig config) {
            nativeSurfaceCreated();
            Log.d(TAG, "🖌️ OpenGL表面已创建");
        }
        
        @Override
        public void onSurfaceChanged(GL10 gl, int width, int height) {
            nativeSurfaceChanged(width, height);
            Log.d(TAG, "📐 OpenGL表面尺寸改变: " + width + "x" + height);
        }
        
        @Override
        public void onDrawFrame(GL10 gl) {
            // 直接绘制帧
            nativeDrawFrame();
        }
    }
}