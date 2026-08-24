package com.example.xposedfloatingwindow;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.util.AttributeSet;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.Nullable;
import com.google.android.material.shape.CornerFamily;
import com.google.android.material.shape.MaterialShapeDrawable;
import com.google.android.material.shape.ShapeAppearanceModel;
import android.graphics.PixelFormat;

public class Keybind2 extends LinearLayout {
    private static final String TAG = "Keybind2";
    private static final int COLOR_BG_DARK = 0xFF222222;
    private static final int COLOR_DRAG_AREA = 0xFF64B5F6;
    private static final int COLOR_TEXT_WHITE = Color.rgb(245, 245, 245);
    private static final int COLOR_TRACK_DEFAULT = 0xFF444444;
    
    private View switchTrack;
    private View switchThumb;
    private boolean isEnabled = false;
    private ValueAnimator colorAnimator;
    private ValueAnimator positionAnimator;
    
    private FrameLayout floatingButton;
    private TextView functionListText;
    private MaterialShapeDrawable buttonBackground;
    private MaterialShapeDrawable trackBackground;
    private MaterialShapeDrawable thumbBackground;
    private boolean isButtonActive = false;
    private float initialX, initialY;
    private float initialTouchX, initialTouchY;
    
    private TestUi testUi;
    private WindowManager windowManager;
    private WindowManager.LayoutParams floatingButtonParams;
    
    public Keybind2(Context context) { 
        super(context); 
        init(); 
    }
    
    public Keybind2(Context context, @Nullable AttributeSet attrs) { 
        super(context, attrs); 
        init(); 
    }
    
    public Keybind2(Context context, @Nullable AttributeSet attrs, int defStyleAttr) { 
        super(context, attrs, defStyleAttr); 
        init(); 
    }
    
    public void setTestUi(TestUi testUi) {
        this.testUi = testUi;
        Log.d(TAG, "TestUi instance set");
    }
    
    private int currentStrokeColor = COLOR_TEXT_WHITE;

    private void init() {
        setOrientation(HORIZONTAL);
        setLayoutParams(new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT));
        setPadding(-3, dpToPx(5), 0, dpToPx(5));
        setGravity(Gravity.CENTER_VERTICAL);
        
        // 初始化WindowManager
        windowManager = (WindowManager) getContext().getSystemService(Context.WINDOW_SERVICE);
        
        // 文本标签
        TextView keybindLabel = new TextView(getContext());
        keybindLabel.setText("快捷键");
        keybindLabel.setTextColor(COLOR_TEXT_WHITE);
        keybindLabel.setTextSize(14);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                0, 
                LayoutParams.WRAP_CONTENT, 
                1);
        addView(keybindLabel, labelParams);
        
        // 开关容器
        LinearLayout switchContainer = new LinearLayout(getContext());
        switchContainer.setOrientation(HORIZONTAL);
        switchContainer.setGravity(Gravity.CENTER_VERTICAL);
        
        // 轨道 - 使用MaterialShapeDrawable
        switchTrack = new View(getContext());
        ShapeAppearanceModel trackShapeModel = new ShapeAppearanceModel()
                .toBuilder()
                .setAllCorners(CornerFamily.ROUNDED, dpToPx(20))
                .build();
        trackBackground = new MaterialShapeDrawable(trackShapeModel);
        trackBackground.setFillColor(android.content.res.ColorStateList.valueOf(COLOR_TRACK_DEFAULT));
        switchTrack.setBackground(trackBackground);
        
        LinearLayout.LayoutParams trackParams = new LinearLayout.LayoutParams(
                dpToPx(35),
                dpToPx(15)
        );
        switchTrack.setLayoutParams(trackParams);
        
        // 滑块 - 使用MaterialShapeDrawable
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
        
        // 创建一个容器来放置滑块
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
        
        // 初始化浮动按钮
        initFloatingButton();
        Log.d(TAG, "Keybind2 initialized");
    }
    
    private void initFloatingButton() {
        // 创建浮动按钮容器
        floatingButton = new FrameLayout(getContext());
        
        // 设置WindowManager参数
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
        floatingButtonParams.x = dpToPx(20); // 与Keybind1位置错开
        floatingButtonParams.y = dpToPx(20);
        
        // 使用MaterialShapeDrawable实现圆角和边框效果
        ShapeAppearanceModel buttonShapeModel = new ShapeAppearanceModel()
                .toBuilder()
                .setAllCorners(CornerFamily.ROUNDED, dpToPx(5))
                .build();
        buttonBackground = new MaterialShapeDrawable(buttonShapeModel);
        buttonBackground.setFillColor(android.content.res.ColorStateList.valueOf(Color.BLACK));
        buttonBackground.setStrokeWidth(dpToPx(0.8f));
        buttonBackground.setStrokeColor(android.content.res.ColorStateList.valueOf(COLOR_TEXT_WHITE));
        floatingButton.setBackground(buttonBackground);
        
        // 添加功能列表文字
        functionListText = new TextView(getContext());
        functionListText.setText("功能列表");
        functionListText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        functionListText.setTextColor(COLOR_TEXT_WHITE);
        functionListText.setGravity(Gravity.CENTER);
        
        FrameLayout.LayoutParams textParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
        floatingButton.addView(functionListText, textParams);
        
        // 设置点击事件 - 改成和Keybind1一样的方式
        floatingButton.setOnClickListener(v -> {
            if (!isEnabled) return; // 如果快捷键未启用，不处理点击
            
            // 直接切换状态
            isButtonActive = !isButtonActive;
            
            // 更新视觉状态
            animateButtonState(isButtonActive);
            
            // 同步到功能栏
            if (testUi != null) {
           //     testUi.setFunctionListEnabled(isButtonActive);
            }
            
            // 根据状态执行相应操作
            if (isButtonActive) {
                Log.d(TAG, "功能列表开启（通过悬浮按钮）");
            } else {
                Log.d(TAG, "功能列表关闭（通过悬浮按钮）");
            }
        });
        
        // 设置拖拽事件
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
                            
                            // 限制在屏幕范围内
                            newX = Math.max(0, Math.min(newX, getScreenWidth() - floatingButtonParams.width));
                            newY = Math.max(0, Math.min(newY, getScreenHeight() - floatingButtonParams.height));
                            
                            // 更新WindowManager位置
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
    
    // 添加状态同步方法 - 和Keybind1一样
    public void syncWithFunctionState(boolean functionEnabled) {
        // 只有当快捷键启用时才同步
        if (!isEnabled) return;
        
        // 更新内部状态
        isButtonActive = functionEnabled;
        
        // 立即更新视觉状态（不使用动画）
        int targetColor = functionEnabled ? COLOR_DRAG_AREA : COLOR_TEXT_WHITE;
        currentStrokeColor = targetColor;
        
        buttonBackground.setStrokeWidth(dpToPx(0.8f));
        buttonBackground.setStrokeColor(android.content.res.ColorStateList.valueOf(targetColor));
        functionListText.setTextColor(targetColor);
        
        floatingButton.invalidate();
        
        Log.d(TAG, "功能列表同步状态: " + functionEnabled);
    }
    
    private int getScreenWidth() {
        return getResources().getDisplayMetrics().widthPixels;
    }
    
    private int getScreenHeight() {
        return getResources().getDisplayMetrics().heightPixels;
    }
    
    // 修改animateButtonState方法 - 和Keybind1一样
    private void animateButtonState(boolean active) {
        int targetColor = active ? COLOR_DRAG_AREA : COLOR_TEXT_WHITE;
        
        ValueAnimator borderAnim = ValueAnimator.ofObject(
            new ArgbEvaluator(),
            currentStrokeColor,
            targetColor
        );
        borderAnim.setDuration(300);
        borderAnim.addUpdateListener(anim -> {
            currentStrokeColor = (int) anim.getAnimatedValue();
            buttonBackground.setStrokeWidth(dpToPx(0.8f));
            buttonBackground.setStrokeColor(android.content.res.ColorStateList.valueOf(currentStrokeColor));
            floatingButton.invalidate();
        });
        
        ValueAnimator textAnim = ValueAnimator.ofObject(
            new ArgbEvaluator(),
            functionListText.getCurrentTextColor(),
            targetColor
        );
        textAnim.setDuration(300);
        textAnim.addUpdateListener(anim -> {
            functionListText.setTextColor((int) anim.getAnimatedValue());
        });
        
        borderAnim.start();
        textAnim.start();
        
        // 更新内部状态
        isButtonActive = active;
    }
    
    // 修改setButtonActive方法 - 和Keybind1一样
    public void setButtonActive(boolean active) {
        if (floatingButton == null || functionListText == null) return;
        
        // 更新内部状态
        isButtonActive = active;
        
        int targetBorderColor = active ? COLOR_DRAG_AREA : COLOR_TEXT_WHITE;
        int targetTextColor = active ? COLOR_DRAG_AREA : COLOR_TEXT_WHITE;

        ValueAnimator borderAnim = ValueAnimator.ofArgb(currentStrokeColor, targetBorderColor);
        borderAnim.setDuration(300);
        borderAnim.addUpdateListener(animation -> {
            currentStrokeColor = (int) animation.getAnimatedValue();
            buttonBackground.setStrokeWidth(dpToPx(0.8f));
            buttonBackground.setStrokeColor(android.content.res.ColorStateList.valueOf(currentStrokeColor));
            floatingButton.invalidate();
        });

        ValueAnimator textAnim = ValueAnimator.ofArgb(functionListText.getCurrentTextColor(), targetTextColor);
        textAnim.setDuration(300);
        textAnim.addUpdateListener(animation -> {
            functionListText.setTextColor((int) animation.getAnimatedValue());
        });

        borderAnim.start();
        textAnim.start();
    }
    
    private int dpToPx(float dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                getResources().getDisplayMetrics()
        );
    }
    
    public void toggle() {
        Log.d(TAG, "Toggle keybind: " + !isEnabled);
        isEnabled = !isEnabled;
        animateSwitch(isEnabled);
        
        if (isEnabled) {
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
                animateButtonState(false);
                if (testUi != null) {
        //            testUi.setFunctionListEnabled(false);
                }
            }
        }
    }
    
    private void animateSwitch(boolean enabled) {
        if (colorAnimator != null) colorAnimator.cancel();
        if (positionAnimator != null) positionAnimator.cancel();
        
        // 颜色动画
        int currentColor = ((MaterialShapeDrawable) switchTrack.getBackground()).getFillColor().getDefaultColor();
        colorAnimator = ValueAnimator.ofObject(
                new ArgbEvaluator(),
                currentColor,
                enabled ? COLOR_DRAG_AREA : COLOR_TRACK_DEFAULT
        );
        colorAnimator.setDuration(300);
        colorAnimator.addUpdateListener(anim -> 
            trackBackground.setFillColor(android.content.res.ColorStateList.valueOf((int) anim.getAnimatedValue())));
        colorAnimator.start();
        
        // 位置动画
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
        if (isEnabled != enabled) {
            isEnabled = enabled;
            animateSwitch(enabled);
            
            if (enabled) {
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
                    animateButtonState(false);
                    if (testUi != null) {
                  //      testUi.setFunctionListEnabled(false);
                    }
                }
            }
        }
    }

    public static Keybind2 addKeybindSwitch(Context context, LinearLayout parentLayout, TestUi testUi) {
        Keybind2 keybindSwitch = new Keybind2(context);
        keybindSwitch.setTestUi(testUi);
        parentLayout.addView(keybindSwitch);
        return keybindSwitch;
    }
}