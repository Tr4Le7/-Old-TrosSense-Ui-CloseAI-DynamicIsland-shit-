package com.example.xposedfloatingwindow;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.util.AttributeSet;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.Nullable;
import com.google.android.material.shape.CornerFamily;
import com.google.android.material.shape.MaterialShapeDrawable;
import com.google.android.material.shape.ShapeAppearanceModel;
import android.graphics.PixelFormat;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.os.Handler;

public class Keybind1 extends LinearLayout {
    private static final String TAG = "Keybind1";
    private static final int COLOR_BG_DARK = 0xFF222222;
    private static final int COLOR_DRAG_AREA = 0xFF64B5F6;
    private static final int COLOR_TEXT_WHITE = Color.rgb(245, 245, 245);
    private static final int COLOR_TRACK_DEFAULT = 0xFF444444;
    
    private FrameLayout switchTrack;
    private View switchThumb;
    private boolean isEnabled = false;
    private ValueAnimator colorAnimator;
    private ValueAnimator positionAnimator;
    private ValueAnimator alphaAnimator;
    
    private FrameLayout floatingButton;
    private TextNative.DVDTextGLView dvdTextGLView;
    private MaterialShapeDrawable trackBackground;
    private MaterialShapeDrawable thumbBackground;
    private boolean isButtonActive = false;
    private float initialX, initialY;
    private float initialTouchX, initialTouchY;
    
    private boolean hasGradientApplied = false;
    private boolean isAnimating = false;
    private ValueAnimator buttonStateAnimator;
    
    private TestUi testUi;
    private WindowManager windowManager;
    private WindowManager.LayoutParams floatingButtonParams;
    private boolean isStateSyncInProgress = false;
    
    public Keybind1(Context context) { 
        super(context); 
        init(); 
    }
    
    public Keybind1(Context context, @Nullable AttributeSet attrs) { 
        super(context, attrs); 
        init(); 
    }
    
    public Keybind1(Context context, @Nullable AttributeSet attrs, int defStyleAttr) { 
        super(context, attrs, defStyleAttr); 
        init(); 
    }
    
    public void setTestUi(TestUi testUi) {
        this.testUi = testUi;
        Log.d(TAG, "TestUi instance set");
    }
    
    private int currentStrokeColor = COLOR_TEXT_WHITE;

    private void animateButtonState2(boolean active) {
        int targetColor = active ? COLOR_DRAG_AREA : COLOR_TEXT_WHITE;
        
        ValueAnimator borderAnim = ValueAnimator.ofObject(
            new ArgbEvaluator(),
            currentStrokeColor,
            targetColor
        );
        borderAnim.setDuration(300);
        borderAnim.addUpdateListener(anim -> {
            currentStrokeColor = (int) anim.getAnimatedValue();
            floatingButton.invalidate();
        });
        
        borderAnim.start();
    }
    
    private void init() {
        setOrientation(HORIZONTAL);
        setLayoutParams(new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT));
        setPadding(-3, dpToPx(5), 0, dpToPx(5));
        setGravity(Gravity.CENTER_VERTICAL);
        
        windowManager = (WindowManager) getContext().getSystemService(Context.WINDOW_SERVICE);
        
        TextView keybindLabel = new TextView(getContext());
        keybindLabel.setText("KeyBind");
        keybindLabel.setTextColor(COLOR_TEXT_WHITE);
        keybindLabel.setTextSize(14);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                0, 
                LayoutParams.WRAP_CONTENT, 
                1);
        addView(keybindLabel, labelParams);
        
        LinearLayout switchContainer = new LinearLayout(getContext());
        switchContainer.setOrientation(HORIZONTAL);
        switchContainer.setGravity(Gravity.CENTER_VERTICAL);
        
        switchTrack = new FrameLayout(getContext());
        
        ShapeAppearanceModel trackShapeModel = new ShapeAppearanceModel()
                .toBuilder()
                .setAllCorners(CornerFamily.ROUNDED, dpToPx(20))
                .build();
        trackBackground = new MaterialShapeDrawable(trackShapeModel);
        trackBackground.setFillColor(android.content.res.ColorStateList.valueOf(COLOR_TRACK_DEFAULT));
        switchTrack.setBackground(trackBackground);
        
        switchTrack.setClipToOutline(true);
        switchTrack.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dpToPx(20));
            }
        });
        
        LinearLayout.LayoutParams trackParams = new LinearLayout.LayoutParams(
                dpToPx(35),
                dpToPx(15)
        );
        switchTrack.setLayoutParams(trackParams);
        
        applyTrackGradient();
        
        switchThumb = new View(getContext());
        ShapeAppearanceModel thumbShapeModel = new ShapeAppearanceModel()
                .toBuilder()
                .setAllCorners(CornerFamily.ROUNDED, dpToPx(7))
                .build();
        thumbBackground = new MaterialShapeDrawable(thumbShapeModel);
        thumbBackground.setFillColor(android.content.res.ColorStateList.valueOf(Color.WHITE));
        switchThumb.setBackground(thumbBackground);
        
        FrameLayout.LayoutParams thumbParams = new FrameLayout.LayoutParams(
                dpToPx(14),
                dpToPx(14)
        );
        thumbParams.gravity = Gravity.CENTER_VERTICAL;
        thumbParams.leftMargin = dpToPx(2);
        switchThumb.setLayoutParams(thumbParams);
        
        FrameLayout trackContainer = new FrameLayout(getContext());
        trackContainer.setLayoutParams(new LinearLayout.LayoutParams(
                dpToPx(35),
                dpToPx(15)
        ));
        trackContainer.setClipChildren(false);
        trackContainer.addView(switchTrack);
        trackContainer.addView(switchThumb);
        
        switchContainer.addView(trackContainer);
        switchContainer.setOnClickListener(v -> toggle());
        addView(switchContainer);
        
        initFloatingButton();
        
        getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            trackBackground.setFillColor(android.content.res.ColorStateList.valueOf(COLOR_TRACK_DEFAULT));
            switchTrack.setBackground(trackBackground);
            Log.d(TAG, "确保滑轨初始背景设置为黑灰色");
        });
        
        // 注册FunctionState监听器 - 完整的双向同步
        FunctionState.registerKeybindListener(new FunctionState.KeybindStateListener() {
            @Override
            public void onKeybindStateChanged(String funcName, boolean enabled) {
                // 只处理 DvdWaterMark 功能的状态变化
                if (!FunctionState.FUNCTION_DVD_WATERMARK.equals(funcName)) return;
                
                // 防止循环调用
                if (isStateSyncInProgress) return;
                
                isStateSyncInProgress = true;
                Log.d(TAG, "Keybind1收到功能状态同步请求: " + funcName + " -> " + enabled);
                
                // 同步激活状态到悬浮按钮
                if (isButtonActive != enabled) {
                    isButtonActive = enabled;
                    animateButtonStateWithTransition(enabled);
                    
                    // 双向同步：如果悬浮按钮状态变化，也要同步到功能开关状态
                    if (isEnabled && enabled) {
                        // 确保功能开关状态与悬浮按钮状态一致
                        FunctionState.setFunctionState(FunctionState.FUNCTION_DVD_WATERMARK, true);
                    }
                }
                
                isStateSyncInProgress = false;
            }
            
            @Override
            public void onKeybindStateChanged(boolean enabled) {
                // 向后兼容：调用新的方法
                onKeybindStateChanged(FunctionState.FUNCTION_DVD_WATERMARK, enabled);
            }
        });
        
        Log.d(TAG, "Keybind1 initialized with TextNative gradient support");
    }
    
    private void applyTrackGradient() {
        if (switchTrack != null && !hasGradientApplied) {
            Log.d(TAG, "为滑轨应用渐变效果");
            
            trackBackground.setFillColor(android.content.res.ColorStateList.valueOf(COLOR_TRACK_DEFAULT));
            switchTrack.setBackground(trackBackground);
            
            UiColorModule.applyForegroundTrackGradient(switchTrack);
            hasGradientApplied = true;
            
            if (switchTrack.getChildCount() > 0) {
                View gradientView = switchTrack.getChildAt(0);
                gradientView.setAlpha(0f);
            }
            
            trackBackground.setFillColor(android.content.res.ColorStateList.valueOf(COLOR_TRACK_DEFAULT));
            switchTrack.setBackground(trackBackground);
        }
    }
    
    private void initFloatingButton() {
        floatingButton = new FrameLayout(getContext());
        
        floatingButtonParams = new WindowManager.LayoutParams(
                dpToPx(65),
                dpToPx(25),
                WindowManager.LayoutParams.TYPE_APPLICATION,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | 
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH |
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS |
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
        );
        floatingButtonParams.gravity = Gravity.TOP | Gravity.START;
        floatingButtonParams.x = dpToPx(30);
        floatingButtonParams.y = dpToPx(30);
        
        View backgroundView = new View(getContext());
        ShapeAppearanceModel backgroundShapeModel = new ShapeAppearanceModel()
                .toBuilder()
                .setAllCorners(CornerFamily.ROUNDED, dpToPx(6))
                .build();
        MaterialShapeDrawable backgroundDrawable = new MaterialShapeDrawable(backgroundShapeModel);
        backgroundDrawable.setFillColor(android.content.res.ColorStateList.valueOf(Color.BLACK));
        backgroundView.setBackground(backgroundDrawable);
        
        FrameLayout.LayoutParams backgroundParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
        floatingButton.addView(backgroundView, backgroundParams);
        
        dvdTextGLView = new TextNative.DVDTextGLView(getContext());
        dvdTextGLView.setText("DVD水印");
        dvdTextGLView.setTextColor(Color.WHITE);
        dvdTextGLView.setBorderColor(Color.WHITE);
        dvdTextGLView.setBorderWidth(1.5f);
        
        FrameLayout.LayoutParams glParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
        floatingButton.addView(dvdTextGLView, glParams);
        
        // 悬浮按钮点击事件 - 完整的双向同步
        floatingButton.setOnClickListener(v -> {
            if (isEnabled && !isAnimating) {
                boolean newActiveState = !isButtonActive;
                isButtonActive = newActiveState;
                
                if (!isStateSyncInProgress) {
                    isStateSyncInProgress = true;
                    // 双向同步：悬浮按钮状态变化时同步到功能状态
                    FunctionState.setFunctionState(FunctionState.FUNCTION_DVD_WATERMARK, newActiveState);
                    isStateSyncInProgress = false;
                }
                
                // 控制实际功能Function1的开和关
                if (newActiveState) {
                    Function1.enable();
                    Log.d(TAG, "Function1开启 - 通过悬浮按钮");
                } else {
                    Function1.disable();
                    Log.d(TAG, "Function1关闭 - 通过悬浮按钮");
                }
                
                animateButtonStateWithTransition(newActiveState);
            }
        });
        
        floatingButton.setOnTouchListener(new View.OnTouchListener() {
            private boolean isDragging = false;
            private final float touchSlop = ViewConfiguration.get(getContext()).getScaledTouchSlop();

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = floatingButtonParams.x;
                        initialY = floatingButtonParams.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        isDragging = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float deltaX = Math.abs(event.getRawX() - initialTouchX);
                        float deltaY = Math.abs(event.getRawY() - initialTouchY);
                        
                        if (!isDragging && (deltaX > touchSlop || deltaY > touchSlop)) {
                            isDragging = true;
                        }
                        
                        if (isDragging) {
                            float newX = initialX + (event.getRawX() - initialTouchX);
                            float newY = initialY + (event.getRawY() - initialTouchY);
                            
                            newX = Math.max(0, Math.min(newX, getScreenWidth() - floatingButtonParams.width));
                            newY = Math.max(0, Math.min(newY, getScreenHeight() - floatingButtonParams.height));
                            
                            floatingButtonParams.x = (int) newX;
                            floatingButtonParams.y = (int) newY;
                            windowManager.updateViewLayout(floatingButton, floatingButtonParams);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!isDragging) {
                            view.performClick();
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
    }
    
    private void animateButtonStateWithTransition(boolean active) {
        if (dvdTextGLView == null) return;
        
        isAnimating = true;
        float targetMixFactor = active ? 1.0f : 0.0f;
        
        Log.d(TAG, "开始按钮状态动画: " + (active ? "激活" : "关闭") + ", 目标混合因子: " + targetMixFactor);
        
        dvdTextGLView.animateMixFactor(targetMixFactor, 300);
        
        new Handler().postDelayed(() -> {
            isAnimating = false;
            if (active) {
                showGradient();
            } else {
                hideGradient();
            }
            Log.d(TAG, "按钮状态动画完成: " + (active ? "激活" : "关闭"));
        }, 300);
    }
    
    private void showGradient() {
        if (dvdTextGLView != null) {
            dvdTextGLView.setMixFactor(1.0f);
        }
        Log.d(TAG, "显示动态渐变色");
    }
    
    private void hideGradient() {
        if (dvdTextGLView != null) {
            dvdTextGLView.setMixFactor(0.0f);
        }
        Log.d(TAG, "隐藏动态渐变色");
    }
    
    public void syncButtonState(boolean active) {
        if (isButtonActive != active) {
            isButtonActive = active;
            animateButtonStateWithTransition(active);
            
            // 同步实际功能Function1
            if (active) {
                Function1.enable();
                Log.d(TAG, "Function1开启 - 通过功能栏同步");
            } else {
                Function1.disable();
                Log.d(TAG, "Function1关闭 - 通过功能栏同步");
            }
        }
    }
    
    private int getScreenWidth() {
        return getResources().getDisplayMetrics().widthPixels;
    }
    
    private int getScreenHeight() {
        return getResources().getDisplayMetrics().heightPixels;
    }
    
    private int dpToPx(float dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                getResources().getDisplayMetrics()
        );
    }
    
    /**
     * 切换开关状态 - 控制悬浮按钮显示隐藏（完整的双向同步）
     */
    public void toggle() {
        if (isAnimating) {
            Log.d(TAG, "动画进行中，忽略切换请求");
            return;
        }
        
        Log.d(TAG, "Toggle keybind: " + !isEnabled);
        isEnabled = !isEnabled;
        animateSwitch(isEnabled);
        
        // 双向同步：开关状态变化时同步到功能状态
        if (!isStateSyncInProgress) {
            isStateSyncInProgress = true;
            FunctionState.setFunctionState(FunctionState.FUNCTION_DVD_WATERMARK, isEnabled);
            isStateSyncInProgress = false;
        }
        
        if (isEnabled) {
            applyTrackGradient();
            
            if (floatingButton.getWindowToken() == null) {
                try {
                    windowManager.addView(floatingButton, floatingButtonParams);
                    Log.d(TAG, "Floating button added to WindowManager");
                } catch (Exception e) {
                    Log.e(TAG, "Failed to add floating button to WindowManager: " + e.getMessage());
                }
            }
        } else {
            if (floatingButton.getWindowToken() != null) {
                try {
                    windowManager.removeView(floatingButton);
                    Log.d(TAG, "Floating button removed from WindowManager");
                } catch (Exception e) {
                    Log.e(TAG, "Failed to remove floating button from WindowManager: " + e.getMessage());
                }
            }
            if (isButtonActive) {
                isButtonActive = false;
                if (dvdTextGLView != null) {
                    dvdTextGLView.setMixFactor(0.0f);
                }
                floatingButton.invalidate();
                
                // 双向同步：关闭开关时也关闭功能状态
                if (!isStateSyncInProgress) {
                    isStateSyncInProgress = true;
                    FunctionState.setFunctionState(FunctionState.FUNCTION_DVD_WATERMARK, false);
                    isStateSyncInProgress = false;
                }
            }
            
            if (hasGradientApplied && switchTrack != null && switchTrack.getChildCount() > 0) {
                View gradientView = switchTrack.getChildAt(0);
                gradientView.setAlpha(0f);
                trackBackground.setFillColor(android.content.res.ColorStateList.valueOf(COLOR_TRACK_DEFAULT));
                switchTrack.setBackground(trackBackground);
            }
        }
    }
    
    private void animateSwitch(boolean enabled) {
        if (colorAnimator != null) colorAnimator.cancel();
        if (positionAnimator != null) positionAnimator.cancel();
        if (alphaAnimator != null) alphaAnimator.cancel();
        
        if (hasGradientApplied && switchTrack != null && switchTrack.getChildCount() > 0) {
            final View gradientView = switchTrack.getChildAt(0);
            
            alphaAnimator = ValueAnimator.ofFloat(gradientView.getAlpha(), enabled ? 1f : 0f);
            alphaAnimator.setDuration(300);
            alphaAnimator.addUpdateListener(anim -> {
                float alpha = (float) anim.getAnimatedValue();
                gradientView.setAlpha(alpha);
                
                if (enabled) {
                    if (alpha > 0.9f) {
                        trackBackground.setFillColor(android.content.res.ColorStateList.valueOf(Color.TRANSPARENT));
                    } else {
                        trackBackground.setFillColor(android.content.res.ColorStateList.valueOf(COLOR_TRACK_DEFAULT));
                    }
                } else {
                    trackBackground.setFillColor(android.content.res.ColorStateList.valueOf(COLOR_TRACK_DEFAULT));
                }
                switchTrack.setBackground(trackBackground);
            });
            
            alphaAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator animation) {
                    if (!enabled) {
                        trackBackground.setFillColor(android.content.res.ColorStateList.valueOf(COLOR_TRACK_DEFAULT));
                        switchTrack.setBackground(trackBackground);
                    }
                }
            });
            
            alphaAnimator.start();
        } else {
            int currentColor = trackBackground.getFillColor().getDefaultColor();
            colorAnimator = ValueAnimator.ofObject(
                    new ArgbEvaluator(),
                    currentColor,
                    enabled ? COLOR_DRAG_AREA : COLOR_TRACK_DEFAULT
            );
            colorAnimator.setDuration(300);
            colorAnimator.addUpdateListener(anim -> {
                trackBackground.setFillColor(android.content.res.ColorStateList.valueOf((int) anim.getAnimatedValue()));
                switchTrack.setBackground(trackBackground);
            });
            colorAnimator.start();
        }
        
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) switchThumb.getLayoutParams();
        int startMargin = params.leftMargin;
        int endMargin = enabled ? (dpToPx(35) - dpToPx(14) - dpToPx(2)) : dpToPx(2);
        
        positionAnimator = ValueAnimator.ofInt(startMargin, endMargin);
        positionAnimator.setDuration(300);
        positionAnimator.addUpdateListener(anim -> {
            params.leftMargin = (int) anim.getAnimatedValue();
            switchThumb.setLayoutParams(params);
        });
        positionAnimator.start();
    }
    
    public boolean isEnabled() { 
        return isEnabled; 
    }
    
    public void setEnabled(boolean enabled) {
        if (isAnimating) {
            Log.d(TAG, "动画进行中，忽略设置启用状态请求");
            return;
        }
        
        if (isEnabled != enabled) {
            // 双向同步：开关状态变化时同步到功能状态
            if (!isStateSyncInProgress) {
                isStateSyncInProgress = true;
                FunctionState.setFunctionState(FunctionState.FUNCTION_DVD_WATERMARK, enabled);
                isStateSyncInProgress = false;
            }
            
            isEnabled = enabled;
            animateSwitch(enabled);
            
            if (enabled) {
                applyTrackGradient();
                
                if (floatingButton.getWindowToken() == null) {
                    try {
                        windowManager.addView(floatingButton, floatingButtonParams);
                    } catch (Exception e) {
                        Log.e(TAG, "Failed to add floating button to WindowManager: " + e.getMessage());
                    }
                }
            } else {
                if (floatingButton.getWindowToken() != null) {
                    try {
                        windowManager.removeView(floatingButton);
                    } catch (Exception e) {
                        Log.e(TAG, "Failed to remove floating button from WindowManager: " + e.getMessage());
                    }
                }
                if (isButtonActive) {
                    isButtonActive = false;
                    if (dvdTextGLView != null) {
                        dvdTextGLView.setMixFactor(0.0f);
                    }
                    floatingButton.invalidate();
                    
                    // 双向同步：关闭开关时也关闭功能状态
                    if (!isStateSyncInProgress) {
                        isStateSyncInProgress = true;
                        FunctionState.setFunctionState(FunctionState.FUNCTION_DVD_WATERMARK, false);
                        isStateSyncInProgress = false;
                    }
                }
                
                if (hasGradientApplied && switchTrack != null && switchTrack.getChildCount() > 0) {
                    View gradientView = switchTrack.getChildAt(0);
                    gradientView.setAlpha(0f);
                    trackBackground.setFillColor(android.content.res.ColorStateList.valueOf(COLOR_TRACK_DEFAULT));
                    switchTrack.setBackground(trackBackground);
                }
            }
        }
    }

    public static Keybind1 addKeybindSwitch(Context context, LinearLayout parentLayout, TestUi testUi) {
        Keybind1 keybindSwitch = new Keybind1(context);
        keybindSwitch.setTestUi(testUi);
        parentLayout.addView(keybindSwitch);
        return keybindSwitch;
    }
}