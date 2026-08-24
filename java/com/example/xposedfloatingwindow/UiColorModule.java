package com.example.xposedfloatingwindow;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.util.Log;
import android.view.Surface;
import android.view.TextureView;
import android.view.ViewOutlineProvider;
import android.graphics.Color;
import android.graphics.Outline;
import android.util.DisplayMetrics;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.ViewParent;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

public class UiColorModule {
    private static final String TAG = "UiColorModule";
    public static final int TYPE_BORDER = 2;
    public static final int TYPE_SWITCH_ANIMATION = 3;
    public static final int TYPE_DRAG_AREA = 0;
    public static final int TYPE_FUNCTION_ITEM = 1;
    
    // 新增滑轨渐变类型
    public static final int TYPE_SLIDER_TRACK_FG = 6;
    // 在 UiColorModule.java 中添加新的类型常量
public static final int TYPE_TEXT_BORDER = 8; // 文字边框渐变类型

    // Native渲染器类
    public static class NativeRenderer {
        static {
            System.loadLibrary("libajarAI");
        }
        
        private long nativePtr;
        
        public native long nativeCreateRenderer(Surface surface, int width, int height, int type);
        public native void nativeStartRendering(long nativePtr);
        public native void nativeStopRendering(long nativePtr);
        public native void nativeUpdateSize(long nativePtr, int width, int height);
        
        public void createRenderer(Surface surface, int width, int height, int type) {
            nativePtr = nativeCreateRenderer(surface, width, height, type);
        }
        
        public void startRendering() {
            if (nativePtr != 0) {
                nativeStartRendering(nativePtr);
            }
        }
        
        public void stopRendering() {
            if (nativePtr != 0) {
                nativeStopRendering(nativePtr);
                nativePtr = 0;
            }
        }
        
        public void updateSize(int width, int height) {
            if (nativePtr != 0) {
                nativeUpdateSize(nativePtr, width, height);
            }
        }
    }

    // TextureView版本的渐变渲染器
    public static class TextureGradientView extends TextureView implements TextureView.SurfaceTextureListener {
        private NativeRenderer renderer;
        private Thread renderThread;
        private volatile boolean isRendering = false;
        private int gradientType;

        public TextureGradientView(Context context, int type) {
            super(context);
            this.gradientType = type;
            setSurfaceTextureListener(this);
            setOpaque(false);
        }
        
        public NativeRenderer getRenderer() {
            return renderer;
        }
        
        @Override
        public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
            renderer = new NativeRenderer();
            Surface renderSurface = new Surface(surface);
            renderer.createRenderer(renderSurface, width, height, gradientType);
            isRendering = true;
            
            // 在新的线程中启动渲染
            renderThread = new Thread(() -> {
                renderer.startRendering();
            });
            renderThread.start();
        }

        @Override
        public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {
            if (renderer != null) {
                renderer.updateSize(width, height);
            }
        }

        @Override
        public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
            isRendering = false;
            if (renderer != null) {
                renderer.stopRendering();
                renderer = null;
            }
            if (renderThread != null) {
                try {
                    renderThread.interrupt();
                    renderThread.join(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                renderThread = null;
            }
            return true;
        }

        @Override
        public void onSurfaceTextureUpdated(SurfaceTexture surface) {}
    }

    // 边框渐变方法
    public static void applyBorderGradient(FrameLayout mainContainer) {
        // 检查是否已经应用了渐变
        if (mainContainer.getChildCount() > 0 && 
            mainContainer.getChildAt(0) instanceof TextureGradientView) {
            TextureGradientView existingView = (TextureGradientView) mainContainer.getChildAt(0);
            if ("border_gradient".equals(existingView.getTag())) {
                return; // 已经应用过渐变，避免重复添加
            }
        }
        
        // 使用TextureView创建渐变边框
        TextureGradientView gradientView = new TextureGradientView(mainContainer.getContext(), TYPE_BORDER);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        );
        gradientView.setLayoutParams(params);
        
        // 将渐变层添加为第一个子视图（作为背景层）
        mainContainer.addView(gradientView, 0);
        
        // 设置渐变视图的标签
        gradientView.setTag("border_gradient");
    }

    
    
    
    
 // 在UiColorModule.java中修改setGradientVisibilityWithAnimation方法
public static void setGradientVisibilityWithAnimation(final View view, final boolean visible, final int duration) {
    ViewParent parent = view.getParent();
    if (parent instanceof FrameLayout) {
        FrameLayout container = (FrameLayout) parent;
        Object tag = container.getTag();
        if (tag != null && "gradient_container".equals(tag.toString())) {
            // 找到渐变视图（通常是第一个子视图）
            if (container.getChildCount() > 0) {
                final View gradientView = container.getChildAt(0);
                
                if (visible) {
                    // 淡入动画：从透明到不透明
                    gradientView.setAlpha(0f);
                    gradientView.setVisibility(View.VISIBLE);
                    gradientView.animate()
                        .alpha(1f)
                        .setDuration(duration)
                        .setInterpolator(new AccelerateDecelerateInterpolator())
                        .withStartAction(new Runnable() {
                            @Override
                            public void run() {
                                gradientView.setVisibility(View.VISIBLE);
                                // 确保原始视图背景透明以显示渐变
                                view.setBackgroundColor(Color.TRANSPARENT);
                            }
                        })
                        .withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                gradientView.setAlpha(1f);
                            }
                        })
                        .start();
                    
                } else {
                    // 淡出动画：从不透明到透明
                    gradientView.animate()
                        .alpha(0f)
                        .setDuration(duration)
                        .setInterpolator(new AccelerateDecelerateInterpolator())
                        .withStartAction(new Runnable() {
                            @Override
                            public void run() {
                                // 确保在动画开始时视图是可见的
                                gradientView.setVisibility(View.VISIBLE);
                            }
                        })
                        .withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                gradientView.setVisibility(View.GONE);
                                gradientView.setAlpha(1f); // 重置透明度以备下次使用
                                
                                // 重要：动画结束后设置原始视图的背景色为暗色
                                view.setBackgroundColor(0xFF222222); // COLOR_BG_DARK
                                
                                // 强制刷新视图
                                view.invalidate();
                                container.invalidate();
                            }
                        })
                        .start();
                }
            }
        }
    } else {
        // 如果没有渐变容器，直接设置背景色
        view.setBackgroundColor(visible ? Color.TRANSPARENT : 0xFF222222);
    }
}

        // 只为前景轨道应用渐变的方法
    public static void applyForegroundTrackGradient(View foregroundTrack) {
        Log.d(TAG, "应用前景轨道渐变");
        
        // 直接创建渐变视图并添加到前景轨道中
        TextureGradientView gradientView = new TextureGradientView(foregroundTrack.getContext(), TYPE_SLIDER_TRACK_FG);
        
        // 设置渐变视图参数 - 充满前景轨道
        FrameLayout.LayoutParams gradientParams = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        );
        gradientView.setLayoutParams(gradientParams);
        
        // 设置圆角裁剪
        gradientView.setClipToOutline(true);
        gradientView.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dpToPx(foregroundTrack.getContext(), 25));
            }
        });
        
        // 确保渐变层不拦截点击事件
        gradientView.setClickable(false);
        gradientView.setFocusable(false);
        gradientView.setFocusableInTouchMode(false);
        gradientView.setOnTouchListener((v, event) -> false);
        
        // 移除前景轨道原有背景
        foregroundTrack.setBackground(null);
        
        // 将渐变视图添加到前景轨道的最底层
        if (foregroundTrack instanceof ViewGroup) {
            ((ViewGroup) foregroundTrack).addView(gradientView, 0);
            Log.d(TAG, "渐变视图已添加到前景轨道");
        }
    }
    
        // 工具方法：dp转px
    private static int dpToPx(Context context, int dp) {
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        return (int) (dp * metrics.density);
    }
}