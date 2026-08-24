package com.example.xposedfloatingwindow;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.View;
import android.view.WindowManager;
import android.animation.ValueAnimator;

public class Function1 {
    private static Function1 instance;
    private Context context;
    private DvdWatermarkView watermarkView;
    private boolean isEnabled = false;
    private WindowManager windowManager;
    private WindowManager.LayoutParams layoutParams;

    public Function1(Context context) {
        this.context = context;
        this.windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
    }

    public static synchronized Function1 getInstance(Context context) {
        if (instance == null) {
            instance = new Function1(context);
        }
        return instance;
    }

    public static void enable() {
        if (instance != null && !instance.isEnabled) {
            instance.showWatermark();
            instance.isEnabled = true;
        }
    }

    public static void disable() {
        if (instance != null && instance.isEnabled) {
            instance.hideWatermark();
            instance.isEnabled = false;
        }
    }

    public static void toggle(boolean enable) {
        if (enable) {
            enable();
        } else {
            disable();
        }
    }

    public static void setWatermarkText(String text) {
        if (instance != null && instance.watermarkView != null) {
            instance.watermarkView.setWatermarkText(text);
        }
    }

    public static void setSecondLineText(String text) {
        if (instance != null && instance.watermarkView != null) {
            instance.watermarkView.setSecondLineText(text);
        }
    }

    public static void setWatermarkAlpha(int alpha) {
        if (instance != null && instance.watermarkView != null) {
            instance.watermarkView.setWatermarkAlpha(alpha);
        }
    }

    public static void setWatermarkTextSize(float scalePercent) {
        if (instance != null && instance.watermarkView != null) {
            instance.watermarkView.setWatermarkTextScale(scalePercent);
        }
    }

    public static void setWatermarkSpeed(float speed) {
        if (instance != null && instance.watermarkView != null) {
            instance.watermarkView.setBaseSpeed(speed);
        }
    }

    public static void animateTextSize(float targetScalePercent, long duration) {
        if (instance != null && instance.watermarkView != null) {
            instance.watermarkView.animateTextScale(targetScalePercent, duration);
        }
    }

    private void showWatermark() {
        if (watermarkView == null) {
            watermarkView = new DvdWatermarkView(context);
            watermarkView.setWatermarkText("仿TrosSense");
            watermarkView.setSecondLineText("B站Tr4Le7");
            watermarkView.setWatermarkAlpha(128);
            
            // 创建WindowManager布局参数
            layoutParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | 
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS |
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN |
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            );
            
            // 添加到WindowManager
            windowManager.addView(watermarkView, layoutParams);
        }
        watermarkView.setVisibility(View.VISIBLE);
    }

    private void hideWatermark() {
        if (watermarkView != null) {
            watermarkView.setVisibility(View.GONE);
        }
    }

    // 移除视图的方法
    public void removeWatermarkView() {
        if (watermarkView != null && windowManager != null) {
            try {
                windowManager.removeView(watermarkView);
            } catch (Exception e) {
                e.printStackTrace();
            }
            watermarkView = null;
        }
    }

    private static class DvdWatermarkView extends View {
        private static final float BASE_SPEED = 0.3f;
        private static final float MAX_SPEED = 0.3f;
        private static final float MIN_SPEED = 0.3f;
        private static final float LINE_SPACING = 1.5f;
        private static final float BASE_TEXT_SIZE_DP = 21f; // 基础大小为25dp
        private static final float MIN_SCALE_PERCENT = 0f; // 最小放大比例0%
        private static final float MAX_SCALE_PERCENT = 100f; // 最大放大比例100%
        
        private final Paint paint = new Paint();
        private float x, y;
        private float dx = BASE_SPEED, dy = BASE_SPEED;
        private String[] watermarkLines = {"", ""};
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final Runnable animator = this::updatePosition;
        private long lastUpdateTime;
        private Context context;
        private float baseTextSizePx;
        private float currentScalePercent = 0f; // 当前放大百分比，0%表示不放大

        public DvdWatermarkView(Context context) {
            super(context);
            this.context = context;
            this.baseTextSizePx = dpToPx(BASE_TEXT_SIZE_DP);
            init();
            lastUpdateTime = System.currentTimeMillis();
            setClickable(false); // 防止拦截触摸事件
        }

        private void init() {
            paint.setColor(Color.WHITE);
            paint.setAlpha(64);
            // 初始大小为25dp（0%放大）
            paint.setTextSize(baseTextSizePx * (1 + currentScalePercent / 100f));
            paint.setAntiAlias(true);
        }

        // dp转px方法
        private float dpToPx(float dp) {
            return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 
                dp, 
                context.getResources().getDisplayMetrics()
            );
        }

        public void setWatermarkText(String text) {
            watermarkLines[0] = text;
            reposition();
            invalidate();
        }

        public void setSecondLineText(String text) {
            watermarkLines[1] = text;
            reposition();
            invalidate();
        }

        public void setWatermarkAlpha(int alpha) {
            paint.setAlpha(alpha);
            invalidate();
        }

        public void setWatermarkTextScale(float scalePercent) {
            // 限制放大比例在0%-100%之间
            scalePercent = Math.max(MIN_SCALE_PERCENT, Math.min(MAX_SCALE_PERCENT, scalePercent));
            
            float oldSize = paint.getTextSize();
            currentScalePercent = scalePercent;
            
            // 计算新的文本大小：25dp + 25dp × (scalePercent/100)
            float newSize = baseTextSizePx * (1 + scalePercent / 100f);
            paint.setTextSize(newSize);
            
            // 根据文本大小比例调整速度
            if (oldSize > 0) {
                float ratio = newSize / oldSize;
                dx *= ratio;
                dy *= ratio;
            }
            
            dx = Math.max(MIN_SPEED, Math.min(MAX_SPEED, dx));
            dy = Math.max(MIN_SPEED, Math.min(MAX_SPEED, dy));
            
            reposition();
            invalidate();
        }

        public void setBaseSpeed(float speed) {
            float currentSpeed = Math.abs(dx);
            if (currentSpeed > 0) {
                float ratio = speed / currentSpeed;
                dx *= ratio;
                dy *= ratio;
            } else {
                dx = dy = speed;
            }
            
            dx = Math.max(MIN_SPEED, Math.min(MAX_SPEED, dx));
            dy = Math.max(MIN_SPEED, Math.min(MAX_SPEED, dy));
        }

        public void animateTextScale(float targetScalePercent, long duration) {
            float startScalePercent = currentScalePercent;
            ValueAnimator animator = ValueAnimator.ofFloat(startScalePercent, targetScalePercent);
            animator.setDuration(duration);
            animator.addUpdateListener(animation -> {
                setWatermarkTextScale((float) animation.getAnimatedValue());
            });
            animator.start();
        }

        private void reposition() {
            float maxWidth = getMaxLineWidth();
            float totalHeight = getTotalHeight();
            
            x = Math.max(0, Math.min(x, getWidth() - maxWidth));
            y = Math.max(paint.getTextSize(), Math.min(y, getHeight() - totalHeight + paint.getTextSize()));
        }

        private float getMaxLineWidth() {
            float maxWidth = 0;
            for (String line : watermarkLines) {
                if (line != null) {
                    float width = paint.measureText(line);
                    maxWidth = Math.max(maxWidth, width);
                }
            }
            return maxWidth;
        }

        private float getTotalHeight() {
            int visibleLines = 0;
            for (String line : watermarkLines) {
                if (line != null && !line.isEmpty()) {
                    visibleLines++;
                }
            }
            return paint.getTextSize() * visibleLines * LINE_SPACING;
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            float maxWidth = getMaxLineWidth();
            float totalHeight = getTotalHeight();
            x = w / 2f - maxWidth / 2;
            y = h / 2f - totalHeight / 2 + paint.getTextSize();
            if (getVisibility() == VISIBLE) {
                startAnimation();
            }
        }

        private void startAnimation() {
            lastUpdateTime = System.currentTimeMillis();
            handler.post(animator);
        }

        private void updatePosition() {
            long currentTime = System.currentTimeMillis();
            float deltaTime = (currentTime - lastUpdateTime) / 1000f;
            lastUpdateTime = currentTime;

            float moveX = dx * deltaTime * 60;
            float moveY = dy * deltaTime * 60;
            
            x += moveX;
            y += moveY;
            
            float maxWidth = getMaxLineWidth();
            float totalHeight = getTotalHeight();
            
            if (x + maxWidth > getWidth()) {
                x = getWidth() - maxWidth;
                dx = -Math.abs(dx);
            } else if (x < 0) {
                x = 0;
                dx = Math.abs(dx);
            }
            
            if (y + totalHeight > getHeight()) {
                y = getHeight() - totalHeight;
                dy = -Math.abs(dy);
            } else if (y < paint.getTextSize()) {
                y = paint.getTextSize();
                dy = Math.abs(dy);
            }
            
            invalidate();
            handler.postDelayed(animator, 16);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (watermarkLines[0] == null || watermarkLines[0].isEmpty()) return;
            
            // 只测量第一行文字的宽度
            float firstLineWidth = paint.measureText(watermarkLines[0]);
            float lineHeight = paint.getTextSize() * LINE_SPACING;
            
            // 绘制第一行（保持原有位置）
            canvas.drawText(watermarkLines[0], x, y, paint);
            
            // 绘制第二行（以第一行宽度为基准居中）
            if (watermarkLines[1] != null && !watermarkLines[1].isEmpty()) {
                float secondLineWidth = paint.measureText(watermarkLines[1]);
                float secondLineX = x + (firstLineWidth - secondLineWidth) / 2;
                canvas.drawText(watermarkLines[1], secondLineX, y + lineHeight, paint);
            }
        }
        
        @Override
        protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            if (visibility == VISIBLE) {
                startAnimation();
            } else {
                handler.removeCallbacks(animator);
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            handler.removeCallbacks(animator);
        }
    }
}