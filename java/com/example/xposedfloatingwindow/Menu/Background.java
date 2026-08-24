package com.example.xposedfloatingwindow.Menu;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Background {
    private static final int DRAG_THRESHOLD_DP = 5;
    private static final int TOTAL_FRAMES = 178; // 总帧数
    private static final int FRAME_DELAY = 33; // 帧延迟（毫秒），约30fps
    private static final float BRIGHTNESS_FACTOR = 0.5f; // 亮度因子，0.5表示降低到50%亮度
    private static final int FADE_IN_DURATION = 300; // 渐显时长300毫秒
    private static final int FADE_OUT_DURATION = 500; // 渐隐时长500毫秒
    
    // 预加载相关变量
    private static Bitmap[] preloadedDarkFrames;
    private static boolean isPreloading = false;
    private static boolean isPreloaded = false;
    private static ExecutorService preloadExecutor;
    
    private static Activity activity;
    private static WindowManager windowManager;
    private static WindowManager.LayoutParams mainwindowParams;
    private static ImageView floatingView;
    private static Handler animationHandler;
    private static Runnable animationRunnable;
    private static int currentFrame = 1;
    private static boolean isAnimating = false;
    private static int screenWidth, screenHeight;
    
    public static void setActivity(Activity context) {
        activity = context;
        // 设置activity后立即开始预加载
        startPreloadFrames();
    }
    
    /**
     * 开始预加载所有帧
     */
    private static void startPreloadFrames() {
        if (isPreloading || isPreloaded) return;
        
        isPreloading = true;
        
        // 创建单线程线程池用于预加载
        if (preloadExecutor == null) {
            preloadExecutor = Executors.newSingleThreadExecutor();
        }
        
        preloadExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    // 获取屏幕尺寸
                    DisplayMetrics metrics = new DisplayMetrics();
                    activity.getDisplay().getRealMetrics(metrics);
                    screenWidth = metrics.widthPixels;
                    screenHeight = metrics.heightPixels;
                    
                    // 初始化预加载数组
                    preloadedDarkFrames = new Bitmap[TOTAL_FRAMES];
                    
                    for (int i = 0; i < TOTAL_FRAMES; i++) {
                        if (Thread.currentThread().isInterrupted()) {
                            break;
                        }
                        
                        Bitmap frameBitmap = loadFrameBitmap(i + 1);
                        if (frameBitmap != null) {
                            // 应用亮度降低并存储
                            preloadedDarkFrames[i] = darkenBitmap(frameBitmap);
                            // 回收原始bitmap
                            frameBitmap.recycle();
                        }
                        
                        // 每加载10帧稍微休息一下，避免过度占用资源
                        if (i % 10 == 0) {
                            Thread.sleep(10);
                        }
                    }
                    
                    isPreloaded = true;
                    isPreloading = false;
                    
                } catch (Exception e) {
                    e.printStackTrace();
                    isPreloading = false;
                }
            }
        });
    }
    
    public static void startBackground() {
        if (activity == null) {
            throw new IllegalStateException("Activity is null. Please call setActivity() first.");
        }
        addFloatingWindow2();
    }
    
    private static void addFloatingWindow2() {
        try {
            windowManager = (WindowManager) activity.getSystemService(Activity.WINDOW_SERVICE);
            
            // 获取屏幕尺寸（如果预加载时已获取则使用缓存值）
            if (screenWidth == 0 || screenHeight == 0) {
                DisplayMetrics metrics = new DisplayMetrics();
                activity.getDisplay().getRealMetrics(metrics);
                screenWidth = metrics.widthPixels;
                screenHeight = metrics.heightPixels;
            }

            // 创建悬浮窗
            floatingView = new ImageView(activity);
            floatingView.setScaleType(ImageView.ScaleType.FIT_XY); // 使用FIT_XY确保完全填充
            
            // 启用硬件加速
            floatingView.setLayerType(View.LAYER_TYPE_HARDWARE, null);

            // 设置窗口参数 - 全屏显示
            mainwindowParams = new WindowManager.LayoutParams(
                screenWidth, screenHeight,
                WindowManager.LayoutParams.TYPE_DRAWN_APPLICATION,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH |
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS |
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            );
            
            // 全屏显示
            mainwindowParams.x = 0;
            mainwindowParams.y = 0;
            mainwindowParams.gravity = Gravity.TOP | Gravity.START;

            // 初始化动画Handler
            animationHandler = new Handler();
            
            // 移除所有触摸事件
            floatingView.setOnTouchListener(null);

            // 添加点击关闭功能
            floatingView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    removeFloatingWindow();
                }
            });

            // 添加主悬浮窗
            windowManager.addView(floatingView, mainwindowParams);
            
            // 先设置透明度为0，然后开始渐显动画
            floatingView.setAlpha(0f);
            
            // 开始渐显动画
            startFadeInAnimation();
            
            // 开始帧动画
            startAnimation();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    /**
     * 开始渐显动画
     */
    private static void startFadeInAnimation() {
        if (floatingView == null) return;
        
        floatingView.animate()
                .alpha(1f)
                .setDuration(FADE_IN_DURATION)
                .setListener(new android.animation.Animator.AnimatorListener() {
                    @Override
                    public void onAnimationStart(android.animation.Animator animation) {}
                    
                    @Override
                    public void onAnimationEnd(android.animation.Animator animation) {
                        if (floatingView != null) {
                            floatingView.setAlpha(1f);
                        }
                    }
                    
                    @Override
                    public void onAnimationCancel(android.animation.Animator animation) {
                        if (floatingView != null) {
                            floatingView.setAlpha(1f);
                        }
                    }
                    
                    @Override
                    public void onAnimationRepeat(android.animation.Animator animation) {}
                })
                .start();
    }
    
    private static void startAnimation() {
        if (isAnimating) return;
        
        isAnimating = true;
        animationRunnable = new Runnable() {
            @Override
            public void run() {
                if (!isAnimating || floatingView == null) return;
                
                try {
                    // 使用预加载的帧（如果可用）
                    if (isPreloaded && preloadedDarkFrames != null) {
                        int index = currentFrame - 1;
                        if (index >= 0 && index < preloadedDarkFrames.length && 
                            preloadedDarkFrames[index] != null) {
                            // 直接设置预加载的暗化帧
                            floatingView.setImageBitmap(preloadedDarkFrames[index]);
                        } else {
                            // 预加载帧不可用，使用备用方案
                            loadFrameDynamically();
                        }
                    } else {
                        // 预加载未完成，使用动态加载
                        loadFrameDynamically();
                    }
                    
                    // 更新到下一帧
                    currentFrame++;
                    if (currentFrame > TOTAL_FRAMES) {
                        currentFrame = 1; // 循环回到第一帧
                    }
                    
                    // 继续下一帧动画
                    if (isAnimating) {
                        animationHandler.postDelayed(this, FRAME_DELAY);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                    // 如果出错，也继续动画
                    if (isAnimating) {
                        animationHandler.postDelayed(this, FRAME_DELAY);
                    }
                }
            }
        };
        
        // 开始动画循环
        animationHandler.post(animationRunnable);
    }
    
    /**
     * 动态加载单帧（备用方案）
     */
    private static void loadFrameDynamically() {
        Bitmap frameBitmap = loadFrameBitmap(currentFrame);
        if (frameBitmap != null) {
            Bitmap darkenedBitmap = darkenBitmap(frameBitmap);
            floatingView.setImageBitmap(darkenedBitmap);
            // 回收原始bitmap
            frameBitmap.recycle();
        }
    }
    
    private static void stopAnimation() {
        isAnimating = false;
        if (animationHandler != null && animationRunnable != null) {
            animationHandler.removeCallbacks(animationRunnable);
        }
    }
    
    private static Bitmap loadFrameBitmap(int frameNumber) {
        return loadFrameBitmap(frameNumber, screenWidth, screenHeight);
    }
    
    private static Bitmap loadFrameBitmap(int frameNumber, int width, int height) {
        try {
            ClassLoader moduleClassLoader = Background.class.getClassLoader();
            if (moduleClassLoader == null) {
                return null;
            }
            
            // 构建帧图片路径
            String framePath = "assets/png/DynamicWallpaper/frame_" + frameNumber + ".png";
            
            // 从assets加载图片
            InputStream is = moduleClassLoader.getResourceAsStream(framePath);
            if (is != null) {
                Bitmap originalBitmap = BitmapFactory.decodeStream(is);
                is.close();
                
                if (originalBitmap != null) {
                    // 将图片缩放到全屏尺寸
                    return Bitmap.createScaledBitmap(originalBitmap, width, height, true);
                }
            }
            
            return null;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
    
    /**
     * 降低图片亮度
     * @param original 原始bitmap
     * @return 降低亮度后的bitmap
     */
    private static Bitmap darkenBitmap(Bitmap original) {
        try {
            Bitmap darkened = Bitmap.createBitmap(original.getWidth(), original.getHeight(), Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(darkened);
            android.graphics.Paint paint = new android.graphics.Paint();
            
            // 创建颜色矩阵来降低亮度
            ColorMatrix colorMatrix = new ColorMatrix();
            colorMatrix.setScale(BRIGHTNESS_FACTOR, BRIGHTNESS_FACTOR, BRIGHTNESS_FACTOR, 1.0f);
            
            paint.setColorFilter(new ColorMatrixColorFilter(colorMatrix));
            canvas.drawBitmap(original, 0, 0, paint);
            
            return darkened;
            
        } catch (Exception e) {
            e.printStackTrace();
            return original;
        }
    }
    
    public static void removeFloatingWindow() {
        stopAnimation(); // 停止动画
        
        if (windowManager != null) {
            try {
                if (floatingView != null) {
                    // 添加渐隐效果
                    floatingView.animate()
                            .alpha(0f)
                            .setDuration(FADE_OUT_DURATION)
                            .withEndAction(new Runnable() {
                                @Override
                                public void run() {
                                    try {
                                        windowManager.removeView(floatingView);
                                        floatingView = null;
                                    } catch (Exception e) {
                                        e.printStackTrace();
                                    }
                                }
                            })
                            .start();
                }
            } catch (Exception e) {
                e.printStackTrace();
                // 如果动画出错，直接移除
                try {
                    if (floatingView != null) {
                        windowManager.removeView(floatingView);
                        floatingView = null;
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            }
        }
        
        // 清理动画资源
        if (animationHandler != null) {
            animationHandler.removeCallbacksAndMessages(null);
        }
        currentFrame = 1;
        isAnimating = false;
    }
    
    /**
     * 清理所有资源，包括预加载的帧
     */
    public static void cleanup() {
        removeFloatingWindow();
        
        // 清理预加载的帧
        if (preloadedDarkFrames != null) {
            for (Bitmap bitmap : preloadedDarkFrames) {
                if (bitmap != null && !bitmap.isRecycled()) {
                    bitmap.recycle();
                }
            }
            preloadedDarkFrames = null;
        }
        
        // 关闭线程池
        if (preloadExecutor != null) {
            preloadExecutor.shutdownNow();
            preloadExecutor = null;
        }
        
        isPreloaded = false;
        isPreloading = false;
    }
    
    private static void updateFloatingWindowPosition() {
        if (windowManager != null && floatingView != null) {
            windowManager.updateViewLayout(floatingView, mainwindowParams);
        }
    }

    private static int dpToPx(int dp) {
        if (activity == null) {
            throw new IllegalStateException("Activity is null. Please call setActivity() first.");
        }
        DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
        return (int) (dp * metrics.density);
    }
    
    /**
     * 获取预加载状态（用于调试）
     */
    public static String getPreloadStatus() {
        return "Preloaded: " + isPreloaded + ", Preloading: " + isPreloading;
    }
}