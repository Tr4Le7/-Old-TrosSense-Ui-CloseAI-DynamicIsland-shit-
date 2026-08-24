package com.example.xposedfloatingwindow;

import android.util.DisplayMetrics;
import android.view.View;
import android.view.WindowManager;
import android.animation.ValueAnimator;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.content.Context;
import android.util.Log;
import android.os.Build;
import android.graphics.PixelFormat;

public class WindowAnimationManager {
    private static final int ANIM_DURATION = 240; // 稍微延长动画时间
    private static final float MIN_SCALE = 0.01f; // 更小的最小缩放比例，确保完全缩小
    
    private final WindowManager windowManager;
    private final Context context;
    
    public WindowAnimationManager(Context context) {
        this.context = context;
        this.windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
    }
    
    // 显示动画：从屏幕中心放大
    public void showFromCenter(View view, WindowManager.LayoutParams params, AnimationCallback callback) {
        // 确保布局参数支持透明度
        if (params.format != PixelFormat.TRANSLUCENT && params.format != PixelFormat.TRANSPARENT) {
            params.format = PixelFormat.TRANSLUCENT;
        }
        
        if (view.getParent() == null) {
            try {
                windowManager.addView(view, params);
            } catch (Exception e) {
                Log.e("WindowAnimation", "添加视图错误: " + e.getMessage());
                if (callback != null) {
                    callback.onAnimationEnd(true);
                }
                return;
            }
        }
        
        // 启用硬件加速
        enableHardwareAcceleration(view);
        
        // 计算屏幕中心在视图坐标系中的位置
        float[] pivot = calculateScreenCenterPivot(view, params);
        view.setPivotX(pivot[0]);
        view.setPivotY(pivot[1]);
        
        view.setVisibility(View.VISIBLE);
        view.setScaleX(MIN_SCALE);
        view.setScaleY(MIN_SCALE);
        view.setAlpha(0f);
        
        // 强制布局和绘制
        view.post(() -> {
            ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
            animator.addUpdateListener(animation -> {
                float progress = (float) animation.getAnimatedValue();
                
                // 使用缓动函数让动画更自然
                float easedProgress = easeOutCubic(progress);
                float scale = MIN_SCALE + (1f - MIN_SCALE) * easedProgress;
                float alpha = easedProgress;
                
                view.setScaleX(scale);
                view.setScaleY(scale);
                view.setAlpha(alpha);
            });
            
            animator.setDuration(ANIM_DURATION);
            animator.setInterpolator(new AccelerateDecelerateInterpolator());
            animator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    // 确保最终状态正确
                    view.setScaleX(1f);
                    view.setScaleY(1f);
                    view.setAlpha(1f);
                    
                    // 动画结束后禁用硬件加速以节省资源
                    disableHardwareAcceleration(view);
                    
                    if (callback != null) {
                        callback.onAnimationEnd(true);
                    }
                }
                
                @Override
                public void onAnimationCancel(Animator animation) {
                    // 动画取消时也禁用硬件加速
                    disableHardwareAcceleration(view);
                }
            });
            
            animator.start();
        });
    }
    
    // 隐藏动画：缩小到屏幕中心
    public void hideToCenter(View view, WindowManager.LayoutParams params, AnimationCallback callback) {
        // 启用硬件加速
        enableHardwareAcceleration(view);
        
        // 计算屏幕中心在视图坐标系中的位置
        float[] pivot = calculateScreenCenterPivot(view, params);
        view.setPivotX(pivot[0]);
        view.setPivotY(pivot[1]);
        
        // 确保视图可见
        view.setVisibility(View.VISIBLE);
        
        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.addUpdateListener(animation -> {
            float progress = (float) animation.getAnimatedValue();
            
            // 使用缓动函数让动画更自然
            float easedProgress = easeInCubic(progress);
            float scale = 1f - (1f - MIN_SCALE) * easedProgress;
            float alpha = 1f - easedProgress;
            
            view.setScaleX(scale);
            view.setScaleY(scale);
            view.setAlpha(alpha);
        });
        
        animator.setDuration(ANIM_DURATION);
        animator.setInterpolator(new AccelerateDecelerateInterpolator());
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                // 先设置不可见
                view.setVisibility(View.GONE);
                
                // 动画结束后再移除视图
                try {
                    if (view.getParent() != null) {
                        windowManager.removeViewImmediate(view); // 使用removeViewImmediate确保立即移除
                    }
                } catch (Exception e) {
                    Log.e("WindowAnimation", "移除视图错误: " + e.getMessage());
                }
                
                // 动画结束后禁用硬件加速
                disableHardwareAcceleration(view);
                
                if (callback != null) {
                    callback.onAnimationEnd(false);
                }
            }
            
            @Override
            public void onAnimationCancel(Animator animation) {
                // 动画取消时也移除视图并禁用硬件加速
                try {
                    if (view.getParent() != null) {
                        windowManager.removeViewImmediate(view);
                    }
                } catch (Exception e) {
                    Log.e("WindowAnimation", "移除视图错误: " + e.getMessage());
                }
                disableHardwareAcceleration(view);
            }
        });
        
        animator.start();
    }
    
    // 替代方法：使用透明度动画配合缩放（更流畅）
    public void hideToCenterSmooth(View view, WindowManager.LayoutParams params, AnimationCallback callback) {
        enableHardwareAcceleration(view);
        
        float[] pivot = calculateScreenCenterPivot(view, params);
        view.setPivotX(pivot[0]);
        view.setPivotY(pivot[1]);
        view.setVisibility(View.VISIBLE);
        
        ValueAnimator scaleAnimator = ValueAnimator.ofFloat(1f, MIN_SCALE);
        ValueAnimator alphaAnimator = ValueAnimator.ofFloat(1f, 0f);
        
        scaleAnimator.addUpdateListener(animation -> {
            float scale = (float) animation.getAnimatedValue();
            view.setScaleX(scale);
            view.setScaleY(scale);
        });
        
        alphaAnimator.addUpdateListener(animation -> {
            float alpha = (float) animation.getAnimatedValue();
            view.setAlpha(alpha);
        });
        
        scaleAnimator.setDuration(ANIM_DURATION);
        alphaAnimator.setDuration(ANIM_DURATION);
        scaleAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        alphaAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        
        scaleAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                view.setVisibility(View.GONE);
                try {
                    if (view.getParent() != null) {
                        windowManager.removeViewImmediate(view);
                    }
                } catch (Exception e) {
                    Log.e("WindowAnimation", "移除视图错误: " + e.getMessage());
                }
                disableHardwareAcceleration(view);
                
                if (callback != null) {
                    callback.onAnimationEnd(false);
                }
            }
        });
        
        // 同时启动两个动画
        scaleAnimator.start();
        alphaAnimator.start();
    }
    
    // 启用硬件加速
    private void enableHardwareAcceleration(View view) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.HONEYCOMB) {
            view.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        }
    }
    
    // 禁用硬件加速
    private void disableHardwareAcceleration(View view) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.HONEYCOMB) {
            view.setLayerType(View.LAYER_TYPE_NONE, null);
        }
    }
    
    // 计算屏幕中心在视图坐标系中的位置
    private float[] calculateScreenCenterPivot(View view, WindowManager.LayoutParams params) {
        DisplayMetrics metrics = new DisplayMetrics();
        windowManager.getDefaultDisplay().getMetrics(metrics);
        
        int screenCenterX = metrics.widthPixels / 2;
        int screenCenterY = metrics.heightPixels / 2;
        
        // 屏幕中心点在视图坐标系中的位置
        float pivotX = screenCenterX - params.x;
        float pivotY = screenCenterY - params.y;
        
        return new float[]{pivotX, pivotY};
    }
    
    // 缓出三次方函数（用于显示动画）
    private float easeOutCubic(float progress) {
        return 1f - (float) Math.pow(1f - progress, 3);
    }
    
    // 缓入三次方函数（用于隐藏动画）
    private float easeInCubic(float progress) {
        return progress * progress * progress;
    }
    
    // 动画回调接口
    public interface AnimationCallback {
        void onAnimationEnd(boolean isShowing);
    }
}