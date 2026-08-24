package com.example.xposedfloatingwindow.Menu;

import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LightingColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class StartAnimationMenu {
    private static final int CIRCLE_SIZE_DP = 80;
    private static final int ICON_SIZE_DP = 48;
    private static final int ANIMATION_DURATION = 3000; // 总时长改为3秒
    private static final int COLOR_THEME = 0xFFF2BCA7;
    
    private static Activity activity;
    private static WindowManager windowManager;
    private static WindowManager.LayoutParams windowParams;
    private static FrameLayout container;
    private static View backgroundView;
    private static FrameLayout graphicContainer;
    private static CircleView circleView;
    private static ImageView finalIconView;
    private static List<ImageView> overlayImages;
    
    // 动画属性
    private static float currentSweepAngle = 300f;
    private static float currentRotation = 0f;
    private static float currentStrokeWidth;
    private static float currentFillProgress = 0f;
    private static float currentCircleScale = 1.0f;
    private static float currentCircleAlpha = 1.0f;
    private static float currentIconAlpha = 0f;
    private static float currentContainerTranslationX = 0f;
    private static float currentContainerTranslationY = 0f;
    private static float currentBackgroundAlpha = 1.0f;
    private static float currentContainerAlpha = 1.0f;
    private static float[] currentOverlayAlphas = new float[]{0f, 0f, 0f};
    private static float[] currentOverlayScales = new float[]{0.5f, 0.5f, 0.5f};
    
    public static void setActivity(Activity context) {
        activity = context;
    }
    
    public static void startAnimation() {
        if (activity == null) {
            throw new IllegalStateException("Activity is null. Please call setActivity() first.");
        }
        showAnimationWindow();
    }
    
    private static void showAnimationWindow() {
        try {
            windowManager = (WindowManager) activity.getSystemService(Activity.WINDOW_SERVICE);
            
            // 获取屏幕尺寸
            DisplayMetrics metrics = new DisplayMetrics();
            activity.getDisplay().getRealMetrics(metrics);
            int screenWidth = metrics.widthPixels;
            int screenHeight = metrics.heightPixels;

            // 创建主容器
            container = new FrameLayout(activity);

            // 设置窗口参数 - 全屏
            windowParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_DRAWN_APPLICATION,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH |
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS |
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            );
            
            windowParams.gravity = Gravity.TOP | Gravity.START;

            // 添加白色背景 - 全屏
            backgroundView = new View(activity);
            backgroundView.setBackgroundColor(0xFF241B18);
            FrameLayout.LayoutParams bgParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            );
            container.addView(backgroundView, bgParams);

            // 创建图形容器 - 用于包含所有动画图形
            graphicContainer = new FrameLayout(activity);
            FrameLayout.LayoutParams graphicParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            );
            graphicParams.gravity = Gravity.CENTER;
            container.addView(graphicContainer, graphicParams);

            // 创建圆形进度视图 - 初始未闭合，缺口在左下角
            circleView = new CircleView(activity);
            int circleSizePx = dpToPx(CIRCLE_SIZE_DP);
            FrameLayout.LayoutParams circleParams = new FrameLayout.LayoutParams(
                circleSizePx, circleSizePx
            );
            circleParams.gravity = Gravity.CENTER;
            graphicContainer.addView(circleView, circleParams);

            // 创建颜色滤镜
            ColorFilter colorFilter = new LightingColorFilter(COLOR_THEME, 0);

            // 创建最终图标视图（初始隐藏）
            finalIconView = new ImageView(activity);
            finalIconView.setScaleType(ImageView.ScaleType.FIT_XY);
            Bitmap iconBitmap = loadBitmapFromAssets("png/Animations/1.png");
            if (iconBitmap != null) {
                finalIconView.setImageBitmap(iconBitmap);
                finalIconView.setColorFilter(colorFilter);
            }
            finalIconView.setAlpha(0f);
            
            int iconSizePx = dpToPx(ICON_SIZE_DP);
            FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(
                iconSizePx, iconSizePx
            );
            iconParams.gravity = Gravity.CENTER;
            graphicContainer.addView(finalIconView, iconParams);

            // 初始化叠加图片列表
            overlayImages = new ArrayList<>();
            String[] overlayNames = {"png/Animations/2.png", "png/Animations/3.png", "png/Animations/4.png"};
            // 为每个叠加图片设置不同的颜色滤镜
            int[] overlayColors = {0xFFCD9178, 0xFFE1AA91, COLOR_THEME};
            
            for (int i = 0; i < overlayNames.length; i++) {
                ImageView overlayView = new ImageView(activity);
                overlayView.setScaleType(ImageView.ScaleType.FIT_XY);
                Bitmap overlayBitmap = loadBitmapFromAssets(overlayNames[i]);
                if (overlayBitmap != null) {
                    overlayView.setImageBitmap(overlayBitmap);
                    // 为每个叠加图片设置不同的颜色滤镜
                    ColorFilter overlayColorFilter = new LightingColorFilter(overlayColors[i], 0);
                    overlayView.setColorFilter(overlayColorFilter);
                }
                overlayView.setAlpha(0f);
                overlayView.setScaleX(0.5f);
                overlayView.setScaleY(0.5f);
                
                // 为每个叠加图片创建独立的布局参数
                FrameLayout.LayoutParams overlayParams = new FrameLayout.LayoutParams(
                    iconSizePx, iconSizePx
                );
                overlayParams.gravity = Gravity.CENTER;
                graphicContainer.addView(overlayView, overlayParams);
                overlayImages.add(overlayView);
            }

            // 初始化动画属性
            currentStrokeWidth = dpToPx(4f);
            circleView.setStrokeWidth(currentStrokeWidth);
            circleView.setSweepAngle(currentSweepAngle);

            // 添加到窗口
            windowManager.addView(container, windowParams);

            // 开始动画序列
            startAnimationSequence(screenWidth, screenHeight);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private static void startAnimationSequence(int screenWidth, int screenHeight) {
    AnimatorSet fullAnimationSet = new AnimatorSet();
    List<Animator> animators = new ArrayList<>();
    
    // 1. 圆圈旋转闭合动画 (0-800ms) - 延长到800ms
    ValueAnimator sweepAnimator = ValueAnimator.ofFloat(300f, 360f);
    sweepAnimator.setDuration(800);
    sweepAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
    sweepAnimator.addUpdateListener(animation -> {
        currentSweepAngle = (float) animation.getAnimatedValue();
        circleView.setSweepAngle(currentSweepAngle);
    });
    animators.add(sweepAnimator);
    
    ValueAnimator rotationAnimator = ValueAnimator.ofFloat(0f, 360f);
    rotationAnimator.setDuration(800);
    rotationAnimator.setInterpolator(new LinearInterpolator());
    rotationAnimator.addUpdateListener(animation -> {
        currentRotation = (float) animation.getAnimatedValue();
        circleView.setRotation(currentRotation);
    });
    animators.add(rotationAnimator);
    
    // 2. 空心圆平滑过渡到实心圆 (600-900ms) - 延长到300ms
    ValueAnimator strokeWidthAnimator = ValueAnimator.ofFloat(dpToPx(4f), dpToPx(CIRCLE_SIZE_DP/2f));
    strokeWidthAnimator.setDuration(300);
    strokeWidthAnimator.setInterpolator(new DecelerateInterpolator());
    strokeWidthAnimator.addUpdateListener(animation -> {
        currentStrokeWidth = (float) animation.getAnimatedValue();
        circleView.setStrokeWidth(currentStrokeWidth);
    });
    strokeWidthAnimator.setStartDelay(600);
    animators.add(strokeWidthAnimator);
    
    ValueAnimator fillAnimator = ValueAnimator.ofFloat(0f, 1f);
    fillAnimator.setDuration(300);
    fillAnimator.setInterpolator(new DecelerateInterpolator());
    fillAnimator.addUpdateListener(animation -> {
        currentFillProgress = (float) animation.getAnimatedValue();
        circleView.setFillProgress(currentFillProgress);
    });
    fillAnimator.setStartDelay(600);
    animators.add(fillAnimator);
    
    // 3. 实心圆缩放到图标大小 (800-1100ms) - 延长到300ms
    ValueAnimator scaleAnimator = ValueAnimator.ofFloat(1.0f, 0.18f);
    scaleAnimator.setDuration(300);
    scaleAnimator.setInterpolator(new DecelerateInterpolator());
    scaleAnimator.addUpdateListener(animation -> {
        currentCircleScale = (float) animation.getAnimatedValue();
        circleView.setScaleX(currentCircleScale);
        circleView.setScaleY(currentCircleScale);
    });
    scaleAnimator.setStartDelay(800);
    animators.add(scaleAnimator);
    
    // 4. 1.png淡入 (1050-1100ms) - 保持50ms，在小圆缩小完成后立即显示
    ValueAnimator iconFadeInAnimator = ValueAnimator.ofFloat(0f, 1f);
    iconFadeInAnimator.setDuration(50);
    iconFadeInAnimator.addUpdateListener(animation -> {
        currentIconAlpha = (float) animation.getAnimatedValue();
        finalIconView.setAlpha(currentIconAlpha);
    });
    iconFadeInAnimator.setStartDelay(1050);
    animators.add(iconFadeInAnimator);
    
    // 5. 小圆淡出 (1150-1200ms) - 在1.png显示50ms后淡出小圆
    ValueAnimator circleFadeOutAnimator = ValueAnimator.ofFloat(1f, 0f);
    circleFadeOutAnimator.setDuration(50);
    circleFadeOutAnimator.addUpdateListener(animation -> {
        currentCircleAlpha = (float) animation.getAnimatedValue();
        circleView.setAlpha(currentCircleAlpha);
    });
    circleFadeOutAnimator.setStartDelay(1150);
    animators.add(circleFadeOutAnimator);
    
    // 6. 计算目标位置
    int iconSizePx = dpToPx(ICON_SIZE_DP);
    int targetX = (screenWidth - iconSizePx) / 2;
    int targetY = (screenHeight - (iconSizePx + dpToPx(30))) / 2 - dpToPx(70);
    
    // 7. 平移动画 (1200-2700ms) - 在小圆淡出后开始平移
    int currentCenterX = screenWidth / 2;
    int currentCenterY = screenHeight / 2;
    
    int moveX = targetX + iconSizePx/2 - currentCenterX;
    int moveY = targetY + iconSizePx/2 - currentCenterY;
    
    ValueAnimator translateXAnimator = ValueAnimator.ofFloat(0, moveX);
    translateXAnimator.setDuration(1500);
    translateXAnimator.setInterpolator(new DecelerateInterpolator());
    translateXAnimator.addUpdateListener(animation -> {
        currentContainerTranslationX = (float) animation.getAnimatedValue();
        graphicContainer.setTranslationX(currentContainerTranslationX);
    });
    translateXAnimator.setStartDelay(1200);
    animators.add(translateXAnimator);
    
    ValueAnimator translateYAnimator = ValueAnimator.ofFloat(0, moveY);
    translateYAnimator.setDuration(1500);
    translateYAnimator.setInterpolator(new DecelerateInterpolator());
    translateYAnimator.addUpdateListener(animation -> {
        currentContainerTranslationY = (float) animation.getAnimatedValue();
        graphicContainer.setTranslationY(currentContainerTranslationY);
    });
    translateYAnimator.setStartDelay(1200);
    animators.add(translateYAnimator);
    
    // 8. 叠加图片动画 (1200-2700ms) - 与平移动画同时开始
    // 8.1 2.png动画 (1200-1700ms) - 延长到500ms
    ValueAnimator overlay1ScaleAnimator = ValueAnimator.ofFloat(0.5f, 1.0f);
    overlay1ScaleAnimator.setDuration(500);
    overlay1ScaleAnimator.setInterpolator(new DecelerateInterpolator());
    overlay1ScaleAnimator.addUpdateListener(animation -> {
        currentOverlayScales[0] = (float) animation.getAnimatedValue();
        overlayImages.get(0).setScaleX(currentOverlayScales[0]);
        overlayImages.get(0).setScaleY(currentOverlayScales[0]);
    });
    overlay1ScaleAnimator.setStartDelay(1200);
    animators.add(overlay1ScaleAnimator);
    
    ValueAnimator overlay1AlphaAnimator = ValueAnimator.ofFloat(0f, 1f);
    overlay1AlphaAnimator.setDuration(500);
    overlay1AlphaAnimator.addUpdateListener(animation -> {
        currentOverlayAlphas[0] = (float) animation.getAnimatedValue();
        overlayImages.get(0).setAlpha(currentOverlayAlphas[0]);
    });
    overlay1AlphaAnimator.setStartDelay(1200);
    animators.add(overlay1AlphaAnimator);
    
    // 8.2 3.png动画 (1700-2200ms) - 延长到500ms
    ValueAnimator overlay2ScaleAnimator = ValueAnimator.ofFloat(0.5f, 1.0f);
    overlay2ScaleAnimator.setDuration(500);
    overlay2ScaleAnimator.setInterpolator(new DecelerateInterpolator());
    overlay2ScaleAnimator.addUpdateListener(animation -> {
        currentOverlayScales[1] = (float) animation.getAnimatedValue();
        overlayImages.get(1).setScaleX(currentOverlayScales[1]);
        overlayImages.get(1).setScaleY(currentOverlayScales[1]);
    });
    overlay2ScaleAnimator.setStartDelay(1700);
    animators.add(overlay2ScaleAnimator);
    
    ValueAnimator overlay2AlphaAnimator = ValueAnimator.ofFloat(0f, 1f);
    overlay2AlphaAnimator.setDuration(500);
    overlay2AlphaAnimator.addUpdateListener(animation -> {
        currentOverlayAlphas[1] = (float) animation.getAnimatedValue();
        overlayImages.get(1).setAlpha(currentOverlayAlphas[1]);
    });
    overlay2AlphaAnimator.setStartDelay(1700);
    animators.add(overlay2AlphaAnimator);
    
    // 8.3 4.png动画 (2200-2700ms) - 延长到500ms
    ValueAnimator overlay3ScaleAnimator = ValueAnimator.ofFloat(0.5f, 1.0f);
    overlay3ScaleAnimator.setDuration(500);
    overlay3ScaleAnimator.setInterpolator(new DecelerateInterpolator());
    overlay3ScaleAnimator.addUpdateListener(animation -> {
        currentOverlayScales[2] = (float) animation.getAnimatedValue();
        overlayImages.get(2).setScaleX(currentOverlayScales[2]);
        overlayImages.get(2).setScaleY(currentOverlayScales[2]);
    });
    overlay3ScaleAnimator.setStartDelay(2200);
    animators.add(overlay3ScaleAnimator);
    
    ValueAnimator overlay3AlphaAnimator = ValueAnimator.ofFloat(0f, 1f);
    overlay3AlphaAnimator.setDuration(500);
    overlay3AlphaAnimator.addUpdateListener(animation -> {
        currentOverlayAlphas[2] = (float) animation.getAnimatedValue();
        overlayImages.get(2).setAlpha(currentOverlayAlphas[2]);
    });
    overlay3AlphaAnimator.setStartDelay(2200);
    animators.add(overlay3AlphaAnimator);
    
    // 9. 在所有动画结束前1秒执行startNextComponents (2600ms)
    ValueAnimator startComponentsAnimator = ValueAnimator.ofFloat(0f, 1f);
    startComponentsAnimator.setDuration(1);
    startComponentsAnimator.addListener(new Animator.AnimatorListener() {
        @Override
        public void onAnimationStart(Animator animation) {}
        
        @Override
        public void onAnimationEnd(Animator animation) {
            // 在所有动画结束前1秒调用startNextComponents
            startNextComponents();
        }
        
        @Override
        public void onAnimationCancel(Animator animation) {}
        
        @Override
        public void onAnimationRepeat(Animator animation) {}
    });
    startComponentsAnimator.setStartDelay(2600); // 总时长3600ms - 1000ms = 2600ms
    animators.add(startComponentsAnimator);
    
    // 10. 最终渐隐动画 (2700-3700ms) - 调整时间以匹配新的动画序列
    ValueAnimator backgroundFadeOutAnimator = ValueAnimator.ofFloat(1f, 0f);
    backgroundFadeOutAnimator.setDuration(200);
    backgroundFadeOutAnimator.addUpdateListener(animation -> {
        currentBackgroundAlpha = (float) animation.getAnimatedValue();
        backgroundView.setAlpha(currentBackgroundAlpha);
    });
    backgroundFadeOutAnimator.setStartDelay(3500); // 延迟到3500ms开始
    animators.add(backgroundFadeOutAnimator);
    
    ValueAnimator containerFadeOutAnimator = ValueAnimator.ofFloat(1f, 0f);
    containerFadeOutAnimator.setDuration(200);
    containerFadeOutAnimator.addUpdateListener(animation -> {
        currentContainerAlpha = (float) animation.getAnimatedValue();
        graphicContainer.setAlpha(currentContainerAlpha);
    });
    containerFadeOutAnimator.addListener(new Animator.AnimatorListener() {
        @Override
        public void onAnimationStart(Animator animation) {}
        
        @Override
        public void onAnimationEnd(Animator animation) {
            // 只移除窗口，startNextComponents已经在2600ms时调用过了
            removeAnimationWindow();
        }
        
        @Override
        public void onAnimationCancel(Animator animation) {
            removeAnimationWindow();
        }
        
        @Override
        public void onAnimationRepeat(Animator animation) {}
    });
    containerFadeOutAnimator.setStartDelay(3500); // 延迟到3500ms开始
    animators.add(containerFadeOutAnimator);
    
    fullAnimationSet.playTogether(animators);
    fullAnimationSet.start();
}
    
    private static void startNextComponents() {
        try {
            Background.setActivity(activity);
            Background.startBackground();
            
            Icon.setActivity2(activity);
            Icon.startIcon();
            
            MainMenu.setActivity3(activity);
            MainMenu.startmenu();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    public static void removeAnimationWindow() {
        if (windowManager != null) {
            try {
                if (container != null) {
                    windowManager.removeView(container);
                    container = null;
                    backgroundView = null;
                    graphicContainer = null;
                    circleView = null;
                    finalIconView = null;
                    if (overlayImages != null) {
                        overlayImages.clear();
                        overlayImages = null;
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
    
    // 自定义圆形视图
    private static class CircleView extends View {
        private Paint paint;
        private Paint fillPaint;
        private float sweepAngle;
        private float strokeWidth;
        private float fillProgress = 0f;
        private boolean isFilling = false;
        
        public CircleView(android.content.Context context) {
            super(context);
            init();
        }
        
        private void init() {
            paint = new Paint();
            paint.setColor(COLOR_THEME);
            paint.setAntiAlias(true);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            
            fillPaint = new Paint();
            fillPaint.setColor(COLOR_THEME);
            fillPaint.setAntiAlias(true);
            fillPaint.setStyle(Paint.Style.FILL);
            
            strokeWidth = dpToPx(4);
            paint.setStrokeWidth(strokeWidth);
            sweepAngle = 300f;
        }
        
        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float centerX = getWidth() / 2f;
            float centerY = getHeight() / 2f;
            float radius = Math.min(centerX, centerY) - strokeWidth / 2;
            
            if (isFilling && fillProgress > 0) {
                // 绘制填充圆
                float fillRadius = radius * fillProgress;
                canvas.drawCircle(centerX, centerY, fillRadius, fillPaint);
            }
            
            // 绘制圆弧 - 保持圆形
            RectF rectF = new RectF(
                centerX - radius,
                centerY - radius,
                centerX + radius,
                centerY + radius
            );
            canvas.drawArc(rectF, 135, sweepAngle, false, paint);
        }
        
        public void setSweepAngle(float angle) {
            this.sweepAngle = angle;
            invalidate();
        }
        
        public float getSweepAngle() {
            return sweepAngle;
        }
        
        public void setStrokeWidth(float width) {
            this.strokeWidth = width;
            paint.setStrokeWidth(width);
            
            // 当线条宽度接近圆半径时，开始填充过程
            float maxStrokeWidth = dpToPx(CIRCLE_SIZE_DP/2f);
            if (width >= maxStrokeWidth * 0.7f) {
                isFilling = true;
            }
            
            invalidate();
        }
        
        public float getStrokeWidth() {
            return strokeWidth;
        }
        
        public void setFillProgress(float progress) {
            this.fillProgress = progress;
            invalidate();
        }
        
        public float getFillProgress() {
            return fillProgress;
        }
    }
    
    private static Bitmap loadBitmapFromAssets(String path) {
        try {
            ClassLoader moduleClassLoader = StartAnimationMenu.class.getClassLoader();
            if (moduleClassLoader == null) {
                return null;
            }
            
            InputStream is = moduleClassLoader.getResourceAsStream("assets/" + path);
            if (is != null) {
                return BitmapFactory.decodeStream(is);
            }
            return null;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
    
    private static int dpToPx(int dp) {
        if (activity == null) {
            throw new IllegalStateException("Activity is null. Please call setActivity() first.");
        }
        DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
        return (int) (dp * metrics.density);
    }
    
    private static int dpToPx(float dp) {
        if (activity == null) {
            throw new IllegalStateException("Activity is null. Please call setActivity() first.");
        }
        DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
        return (int) (dp * metrics.density);
    }
}