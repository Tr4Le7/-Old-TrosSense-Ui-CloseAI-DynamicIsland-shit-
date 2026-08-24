package com.example.xposedfloatingwindow;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Outline;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.Log;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.util.AttributeSet;
import android.view.ViewParent;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewOutlineProvider;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.view.WindowManager;
import android.animation.ValueAnimator;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.content.Context;
import android.content.res.AssetManager;
import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.widget.ImageView;
import android.view.animation.RotateAnimation;
import android.view.animation.Animation;
import android.os.Handler;
import android.os.Looper;
import java.io.InputStream;
import java.util.HashMap;
import androidx.annotation.Nullable;

public class TestUi5 implements LanguageChg.LanguageUpdateCallback, UISyncManager.UIInterface {
    // 尺寸常量
    private static final float UI_SCALE = 0.8f; // 整体缩放比例
    private static final int UI_WIDTH = 500;
    private static final int DRAG_AREA_HEIGHT = 90;
    private static final int MAIN_CONTAINER_HEIGHT = 800;
    private static final int CORNER_RADIUS = 25;
    private static final int FUNCTION1_EXPAND_PANEL_HEIGHT = 500;
    private static final int EXPAND_PANEL_HEIGHT = 100;
    
    // 滑块相关常量
    private static final int SLIDER_CONTAINER_HEIGHT = 60;
    private static final int SIZE_SLIDER_MOVE_THRESHOLD = 3;
    
    // 滑块参数
    private float currentX = 4.25f; // X轴初始值
    private float currentY = 4.25f; // Y轴初始值  
    private float currentRange = 5.25f; // Range初始值
    private float minValue = 0f; // 最小值
    private float maxValue = 10f; // 最大值
    
    private boolean isBorderGradientApplied = false;
    
    // 动画常量
    private static final int ANIM_DURATION = 300;
    // 点击判定常量
    private static final int CLICK_THRESHOLD_DP = 10;
    private static final int ACTION_DELAY_MS = 300;
    // 功能栏常量
    private static final int FUNCTION_ITEM_HEIGHT = 80;
    private static final int SWITCH_WIDTH = 450;
    private static final int EXPAND_WIDTH = 50;

    // 颜色常量
    private static final int COLOR_BG_DARK = 0xFF222222;
    private static final int COLOR_DRAG_AREA = 0xFFF2BCA7;
    private static final int COLOR_TEXT_WHITE = Color.rgb(245, 245, 245);
    private static final int COLOR_BORDER = 0xFFF2BCA7;
    private static final int BORDER_WIDTH = 10;
    private static final int COLOR_EXPAND_BG = 0xFF1A1A1A;
    private static final int COLOR_FUNCTION_ACTIVE = 0xFF64B5F6;
    private static final int COLOR_TRACK_DEFAULT = 0xFF444444;
    private static final int COLOR_TRACK_ACTIVE = COLOR_DRAG_AREA;

    
    //字体
    private static final String FONT_TENACITY_BOLD = "fonts/tenacity-bold.ttf";
    private static final String FONT_TENACITY = "fonts/tenacity.ttf";
    private static final String FONT_ICON = "fonts/icon.ttf";
    private boolean isAutoModifyRunning = false;
    
    private final Activity activity;
    private final FrameLayout mainContainer;
    private boolean isShowing = false;
    private boolean isCollapsed = false;
    private final float clickThresholdPx;
    private long lastActionTime = 0;
    private WindowManager windowManager;
    private WindowManager.LayoutParams layoutParams;
    private LinearLayout dragArea;
    private LinearLayout dragAreaContent;
    private ScrollView contentScrollView;
    private ValueAnimator currentAnim;
    private boolean isClickEnabled = true;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final long CLICK_DEBOUNCE_DELAY = 300;
    private Bitmap originalArrowBitmap;
    private Bitmap whiteArrowBitmap;
    private WindowAnimationManager animationManager;
    private T5KB1KeybindSwitch hitBoxKeybindSwitch;
    private final HashMap<String, Boolean> functionStates = new HashMap<>();
    
    // 语言切换管理器
    private LanguageChg languageChg;
    // 内容区域引用
    private LinearLayout contentArea;
    // 功能项名称数组
    private static final String[] FUNCTION_NAMES = { 
        "AimBot", "AutoClicker", "HitBox", "KillAura",  "Reach", "Team", "Velocity", "InfiniteAura", "AntiBot" 
    };

    // UI同步管理器
    private UISyncManager uiSyncManager;

    private int dpToPx(int dp) {
        DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
        return (int) (dp * metrics.density * UI_SCALE); // 添加缩放因子
    }

    public TestUi5(Activity activity) {
        this.activity = activity;
        initFontManager();
        this.windowManager = (WindowManager) activity.getSystemService(Context.WINDOW_SERVICE);
        this.mainContainer = createMainContainer();
        this.animationManager = new WindowAnimationManager(activity); // 初始化动画管理器
        this.clickThresholdPx = CLICK_THRESHOLD_DP * activity.getResources().getDisplayMetrics().density;
        
        // 初始化语言管理器
        this.languageChg = LanguageChg.getInstance();
        LanguageChg.registerUI(this); // 注册为语言更新监听器
        
        // 初始化UI同步管理器
        this.uiSyncManager = UISyncManager.getInstance();
        uiSyncManager.registerUI(this); // 注册到UISyncManager
        
        activity.runOnUiThread(this::initView);
        setupDragListener();
    }

    private void createLayoutParams() {
        DisplayMetrics metrics = new DisplayMetrics();
        windowManager.getDefaultDisplay().getMetrics(metrics);
        int screenWidth = metrics.widthPixels;
        int screenHeight = metrics.heightPixels;

        int borderWidthPx = dpToPx(BORDER_WIDTH) / 3;
        int uiWidthPx = dpToPx(UI_WIDTH) / 3;
        int mainContainerHeightPx = dpToPx(MAIN_CONTAINER_HEIGHT) / 3;
        
        int totalWidth = uiWidthPx + 2 * borderWidthPx;
        int totalHeight = mainContainerHeightPx + 2 * borderWidthPx;
        int x = dpToPx(40);
        int y = dpToPx(54);

        layoutParams = new WindowManager.LayoutParams(
            totalWidth,
            totalHeight,
            WindowManager.LayoutParams.TYPE_BASE_APPLICATION,
            WindowManager.LayoutParams.FLAG_SPLIT_TOUCH |
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        );
        layoutParams.gravity = Gravity.TOP | Gravity.START;
        layoutParams.x = x;
        layoutParams.y = y;
    }
    
    private interface ValueUpdateListener {
        void onValueUpdate(float value);
    }

    private void initSliderPosition(
        View sliderThumb,
        View foregroundTrack,
        float value,
        float min,
        float max,
        int containerWidth) {
        if (containerWidth == 0) return;

        value = Math.max(min, Math.min(max, value));

        float maxPosition = containerWidth - sliderThumb.getWidth();
        float position = (value - min) / (max - min) * maxPosition;

        FrameLayout.LayoutParams thumbParams =
                (FrameLayout.LayoutParams) sliderThumb.getLayoutParams();
        thumbParams.leftMargin = (int) position;
        sliderThumb.setLayoutParams(thumbParams);

        FrameLayout.LayoutParams foregroundParams =
                (FrameLayout.LayoutParams) foregroundTrack.getLayoutParams();
        foregroundParams.width = (int) (position + sliderThumb.getWidth() / 2);
        foregroundTrack.setLayoutParams(foregroundParams);

        sliderThumb.requestLayout();
        foregroundTrack.requestLayout();
    }

    private void setupSliderTouchListener(
        final FrameLayout sliderContainer,
        final View sliderThumb,
        final View foregroundTrack,
        float initialValue,
        float minValue,
        float maxValue,
        final TextView valueView,
        final ValueUpdateListener listener,
        float sensitivity) {

        final float minVal = minValue;
        final float maxVal = maxValue;
        final float[] currentValue = {initialValue};

        sliderContainer.setOnTouchListener(
                new View.OnTouchListener() {
                    private boolean isThumbTouched = false;
                    private float lastTouchX = 0;
                    private ValueAnimator scaleAnimator;
                    private final float SCALE_NORMAL = 1.0f;
                    private final float SCALE_LARGE = 1.5f;
                    private int thumbStartX = 0;
                    private float touchStartX = 0;

                    private void updateSliderPosition(float value) {
                        if (sliderContainer.getWidth() == 0) return;

                        float maxPosition = sliderContainer.getWidth() - sliderThumb.getWidth();
                        float position = (value - minVal) / (maxVal - minVal) * maxPosition;

                        FrameLayout.LayoutParams thumbParams =
                                (FrameLayout.LayoutParams) sliderThumb.getLayoutParams();
                        thumbParams.leftMargin = (int) position;
                        sliderThumb.setLayoutParams(thumbParams);

                        FrameLayout.LayoutParams foregroundParams =
                                (FrameLayout.LayoutParams) foregroundTrack.getLayoutParams();
                        foregroundParams.width = (int) (position + sliderThumb.getWidth() / 2);
                        foregroundTrack.setLayoutParams(foregroundParams);

                        // 格式化显示，保留2位小数
                        valueView.setText(String.format("%.2f", value));

                        sliderThumb.requestLayout();
                        foregroundTrack.requestLayout();
                    }

                    private void startScaleAnimation(float startScale, float endScale) {
                        if (scaleAnimator != null && scaleAnimator.isRunning()) {
                            scaleAnimator.cancel();
                        }

                        scaleAnimator = ValueAnimator.ofFloat(startScale, endScale);
                        scaleAnimator.setDuration(150);
                        scaleAnimator.addUpdateListener(
                                animation -> {
                                    float scale = (float) animation.getAnimatedValue();
                                    sliderThumb.setScaleX(scale);
                                    sliderThumb.setScaleY(scale);
                                });
                        scaleAnimator.start();
                    }

                    @Override
                    public boolean onTouch(View v, MotionEvent event) {
                        v.getParent().requestDisallowInterceptTouchEvent(true);

                        switch (event.getAction()) {
                            case MotionEvent.ACTION_DOWN:
                                Rect thumbRect = new Rect();
                                sliderThumb.getHitRect(thumbRect);

                                int touchSlop = 20;
                                thumbRect.left -= touchSlop;
                                thumbRect.top -= touchSlop;
                                thumbRect.right += touchSlop;
                                thumbRect.bottom += touchSlop;

                                if (thumbRect.contains((int) event.getX(), (int) event.getY())) {
                                    isThumbTouched = true;
                                    lastTouchX = event.getX();
                                    thumbStartX = sliderThumb.getLeft();
                                    touchStartX = event.getRawX();

                                    startScaleAnimation(SCALE_NORMAL, SCALE_LARGE);
                                    return true;
                                }
                                return false;

                            case MotionEvent.ACTION_MOVE:
                                if (isThumbTouched) {
                                    float deltaX = (event.getRawX() - touchStartX) * sensitivity;

                                    int newPosition = (int) (thumbStartX + deltaX);
                                    int maxPosition =
                                            sliderContainer.getWidth() - sliderThumb.getWidth();
                                    newPosition = Math.min(maxPosition, Math.max(0, newPosition));

                                    float newValue =
                                            minVal + ((float) newPosition / maxPosition * (maxVal - minVal));
                                    newValue = Math.max(minVal, Math.min(maxVal, newValue));

                                    // 四舍五入到小数点后2位
                                    newValue = Math.round(newValue * 100) / 100.0f;

                                    if (newValue != currentValue[0]) {
                                        currentValue[0] = newValue;
                                        updateSliderPosition(newValue);
                                        listener.onValueUpdate(newValue);
                                    }
                                    return true;
                                }
                                return false;

                            case MotionEvent.ACTION_UP:
                            case MotionEvent.ACTION_CANCEL:
                                if (isThumbTouched) {
                                    startScaleAnimation(SCALE_LARGE, SCALE_NORMAL);
                                    isThumbTouched = false;
                                }
                                return true;
                        }
                        return false;
                    }
                });
    }
    
    private FrameLayout createMainContainer() {
        FrameLayout container = new FrameLayout(activity);
        container.setClipToOutline(true);
        container.setZ(1f);
        container.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        
        int borderWidthPx = dpToPx(BORDER_WIDTH) / 3;
        int cornerRadiusPx = dpToPx(CORNER_RADIUS) / 3;
        
        container.setOutlineProvider(
            new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), cornerRadiusPx);
                }
            });

        container.setBackgroundColor(COLOR_BORDER);

        FrameLayout innerContainer = new FrameLayout(activity);
        
        int innerCornerRadius = cornerRadiusPx;
        innerContainer.setClipToOutline(true);
        innerContainer.setOutlineProvider(
            new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), innerCornerRadius);
                }
            });
        
        innerContainer.setBackgroundColor(COLOR_BG_DARK);

        FrameLayout.LayoutParams params =
            new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 
                ViewGroup.LayoutParams.MATCH_PARENT);
        params.setMargins(borderWidthPx, borderWidthPx, borderWidthPx, borderWidthPx);
        innerContainer.setLayoutParams(params);

        container.addView(innerContainer);
        container.setVisibility(View.GONE);
        
        // 延迟应用边框渐变
        container.post(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!isBorderGradientApplied && container.getWidth() > 0 && container.getHeight() > 0) {
                        UiColorModule.applyBorderGradient(mainContainer);
                        isBorderGradientApplied = true;
                    } else if (!isBorderGradientApplied) {
                        container.post(this);
                    }
                } catch (Exception e) {
                    Log.e("TestUi2", "边框渐变加载失败: " + e.getMessage());
                }
            }
        });
        
        return container;
    }


    private void loadArrowBitmaps() {
        try {
            Context moduleContext = activity.createPackageContext(
                    "com.example.xposedfloatingwindow", Context.CONTEXT_IGNORE_SECURITY);

            originalArrowBitmap = PngUnlock.getArrowPng(moduleContext);

            if (originalArrowBitmap != null) {
                whiteArrowBitmap = createWhiteBitmap(originalArrowBitmap);
            }
        } catch (Exception e) {
        }
    }
    
    private void initFontManager() {
        try {
            // 创建模块上下文来访问assets
            Context moduleContext = activity.createPackageContext(
                "com.example.xposedfloatingwindow", 
                Context.CONTEXT_IGNORE_SECURITY
            );
            FontManager.init(moduleContext);
            
            // 检查字体文件是否存在
            Log.d("FontManager", "tenacity-bold.ttf 可用: " + FontManager.isFontAvailable(FONT_TENACITY_BOLD));
            Log.d("FontManager", "tenacity.ttf 可用: " + FontManager.isFontAvailable(FONT_TENACITY));
            Log.d("FontManager", "icon.ttf 可用: " + FontManager.isFontAvailable(FONT_ICON));
            
        } catch (Exception e) {
            Log.e("TestUi2", "初始化字体管理器失败: " + e.getMessage());
        }
    }
    
    private Bitmap createWhiteBitmap(Bitmap original) {
        if (original == null) return null;
        
        Bitmap whiteBitmap = Bitmap.createBitmap(
                original.getWidth(), original.getHeight(), original.getConfig());

        for (int x = 0; x < original.getWidth(); x++) {
            for (int y = 0; y < original.getHeight(); y++) {
                int pixel = original.getPixel(x, y);
                if (Color.alpha(pixel) > 0) {
                    whiteBitmap.setPixel(x, y, Color.WHITE);
                } else {
                    whiteBitmap.setPixel(x, y, Color.TRANSPARENT);
                }
            }
        }
        return whiteBitmap;
    }

    private void initView() {
        loadArrowBitmaps();
        try {
            createLayoutParams();
            
            FrameLayout innerContainer = (FrameLayout) mainContainer.getChildAt(0);

            LinearLayout contentLayout = new LinearLayout(activity);
            contentLayout.setOrientation(LinearLayout.VERTICAL);
            contentLayout.setLayoutParams(
                new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.MATCH_PARENT));
            
            // 拖拽区域 - 使用新的渐变方法
            FrameLayout dragContainer = createDragAreaWithGradient();
            dragArea = (LinearLayout) dragContainer.getChildAt(1); // 获取内容层
            contentLayout.addView(dragContainer);

            // 滚动区域
            contentScrollView = new ScrollView(activity);
            contentScrollView.setLayoutParams(
                new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.MATCH_PARENT));
            contentScrollView.setFillViewport(true);
            contentScrollView.setVerticalScrollBarEnabled(false);
            contentScrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);

            contentArea = new LinearLayout(activity); // 初始化 contentArea
            contentArea.setOrientation(LinearLayout.VERTICAL);
            contentArea.setLayoutParams(
                new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));

            // 功能项
            for (String name : FUNCTION_NAMES) {
                LinearLayout item = createFunctionItem(name);
                setupFunctionItemClick(item, name);
                contentArea.addView(item);
                functionStates.put(name, false);
            }
            

            contentScrollView.addView(contentArea);
            contentLayout.addView(contentScrollView);
            innerContainer.addView(contentLayout);

            windowManager.addView(mainContainer, layoutParams);
            mainContainer.setVisibility(View.GONE);

        } catch (Exception e) {
            Log.e("SimpleUi", "初始化视图错误: " + e.getMessage(), e);
            try {
                if (mainContainer.getParent() != null) {
                    windowManager.removeView(mainContainer);
                }
            } catch (Exception ex) {
                Log.e("SimpleUi", "移除视图错误: " + ex.getMessage(), ex);
            }
        }
    }

    private LinearLayout createFunctionItem(String functionName) {
        int functionItemHeightPx = dpToPx(FUNCTION_ITEM_HEIGHT) / 3;
        int switchWidthPx = dpToPx(SWITCH_WIDTH) / 3;
        int expandWidthPx = dpToPx(EXPAND_WIDTH) / 3;
        
        // 创建主容器 - 使用FrameLayout以容纳渐变层
        FrameLayout itemContainer = new FrameLayout(activity);
        itemContainer.setLayoutParams(
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 
                functionItemHeightPx));

        // 预创建渐变视图但隐藏
        UiColorModule.TextureGradientView gradientView = new UiColorModule.TextureGradientView(
            activity, UiColorModule.TYPE_FUNCTION_ITEM);
        gradientView.setLayoutParams(new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT));
        gradientView.setVisibility(View.GONE);
        gradientView.setAlpha(0f);
        gradientView.setTag("precreated_gradient");
        
        // 确保渐变层不拦截点击事件
        gradientView.setClickable(false);
        gradientView.setFocusable(false);
        gradientView.setFocusableInTouchMode(false);
        gradientView.setOnTouchListener((v, event) -> false);

        // 创建内容行布局
        LinearLayout itemRow = new LinearLayout(activity);
        itemRow.setOrientation(LinearLayout.HORIZONTAL);
        itemRow.setLayoutParams(new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT));
        itemRow.setBackgroundColor(COLOR_BG_DARK);
        
        LinearLayout switchArea = new LinearLayout(activity);
        LinearLayout.LayoutParams switchParams =
            new LinearLayout.LayoutParams(switchWidthPx, ViewGroup.LayoutParams.MATCH_PARENT);
        switchArea.setLayoutParams(switchParams);
        switchArea.setBackgroundColor(Color.TRANSPARENT);
        switchArea.setOrientation(LinearLayout.HORIZONTAL);
        switchArea.setGravity(Gravity.CENTER_VERTICAL);

        TextView itemText = new TextView(activity);
        itemText.setLayoutParams(
            new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 
                ViewGroup.LayoutParams.MATCH_PARENT));
        
        // 使用 LanguageChg 获取当前语言的文本
        String displayText = languageChg.getFunctionText(functionName);
        itemText.setText(displayText);
        
        // 保存功能名称用于切换语言时识别
        itemText.setTag(functionName);
        
        itemText.setTextColor(0xFFB7B7B7);
        itemText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        itemText.setGravity(Gravity.CENTER_VERTICAL);
        int textPaddingPx = dpToPx(20) / 3;
        itemText.setPadding(textPaddingPx, 0, 0, dpToPx(10) / 3);
        switchArea.addView(itemText);
        itemRow.addView(switchArea);
        
        FontManager.setFont(itemText, FONT_TENACITY);

        LinearLayout expandArea = new LinearLayout(activity);
        expandArea.setLayoutParams(
            new LinearLayout.LayoutParams(expandWidthPx, ViewGroup.LayoutParams.MATCH_PARENT));
        expandArea.setBackgroundColor(Color.TRANSPARENT);
        expandArea.setGravity(Gravity.CENTER);

        ImageView arrowIcon = new ImageView(activity);
        if (originalArrowBitmap != null) {
            arrowIcon.setImageBitmap(originalArrowBitmap);
        }
        int arrowSizePx = dpToPx(50) / 3;
        LinearLayout.LayoutParams arrowParams = new LinearLayout.LayoutParams(arrowSizePx, arrowSizePx);
        arrowIcon.setLayoutParams(arrowParams);
        arrowIcon.setTag("arrow_icon");
        expandArea.addView(arrowIcon);
        itemRow.addView(expandArea);

        // 将渐变层和内容行添加到容器
        itemContainer.addView(gradientView); // 渐变层在底层
        itemContainer.addView(itemRow);      // 内容行在上层

        // 创建扩展面板
        LinearLayout expandPanel = new LinearLayout(activity);
        expandPanel.setLayoutParams(
            new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0));
        expandPanel.setBackgroundColor(COLOR_EXPAND_BG);
        expandPanel.setVisibility(View.GONE);
        expandPanel.setOrientation(LinearLayout.VERTICAL);
        int panelPaddingPx = dpToPx(20) / 3;
        expandPanel.setPadding(panelPaddingPx, dpToPx(10) / 3, panelPaddingPx, dpToPx(30) / 3);

        // 为 HitBox 功能添加滑块和选项区
        if ("HitBox".equals(functionName)) {
            addHitBoxSliders(expandPanel);
        }

        // 创建最终的外层容器
        LinearLayout finalContainer = new LinearLayout(activity);
        finalContainer.setOrientation(LinearLayout.VERTICAL);
        finalContainer.setLayoutParams(
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 
                functionItemHeightPx));
        
        finalContainer.addView(itemContainer);
        finalContainer.addView(expandPanel);

        return finalContainer;
    }

    private void setupFunctionItemClick(final LinearLayout item, final String functionName) {
        // 获取itemContainer（FrameLayout）
        FrameLayout itemContainer = (FrameLayout) item.getChildAt(0);
        LinearLayout itemRow = (LinearLayout) itemContainer.getChildAt(1); // 内容行在第二个位置
        View switchArea = itemRow.getChildAt(0);
        View expandArea = itemRow.getChildAt(1);

        switchArea.setOnClickListener(
            v -> {
                boolean currentState = functionStates.get(functionName);
                functionStates.put(functionName, !currentState);
                animateFunctionItemBackground(itemContainer, functionName);
                handleFunctionClick(functionName, !currentState);
            });

        expandArea.setOnClickListener(
            v -> {
                if (!isClickEnabled) return;
                isClickEnabled = false;
                toggleExpandPanel(item, functionName);
                handler.postDelayed(() -> isClickEnabled = true, CLICK_DEBOUNCE_DELAY);
            });
    }

    public void animateFunctionItemBackground(final FrameLayout itemContainer, String functionName) {
    boolean currentState = functionStates.get(functionName);
    
    // 获取内容行和其中的视图
    LinearLayout itemRow = (LinearLayout) itemContainer.getChildAt(1);
    final TextView functionTextView = (TextView) itemRow.findViewWithTag(functionName); // 添加 final
    ImageView arrowIcon = itemRow.findViewWithTag("arrow_icon");

    // 如果找不到，尝试使用旧的 tag
    if (functionTextView == null) {
        TextView tempTextView = itemRow.findViewWithTag("abc");
        if (tempTextView != null) {
            // 对于旧tag的TextView，我们需要做特殊处理
            final TextView oldTextView = tempTextView; // 创建final的局部变量
            handleOldTextViewAnimation(oldTextView, currentState);
            return;
        }
    }

    if (functionTextView == null) return;

    // 文字颜色动画
    int currentTextColor = functionTextView.getCurrentTextColor();
    int targetTextColor = currentState ? Color.WHITE : 0xFFB7B7B7;
    
    ValueAnimator textColorAnim = ValueAnimator.ofArgb(currentTextColor, targetTextColor);
    textColorAnim.setDuration(ANIM_DURATION);
    textColorAnim.addUpdateListener(
        animation -> functionTextView.setTextColor((int) animation.getAnimatedValue()));

    // 简化的渐变动画逻辑
    UiColorModule.TextureGradientView gradientView = itemContainer.findViewWithTag("precreated_gradient");
    if (gradientView != null) {
        if (currentState) {
            // 启用状态：显示渐变
            gradientView.setVisibility(View.VISIBLE);
            gradientView.setAlpha(0f);
            gradientView.animate()
                .alpha(1f)
                .setDuration(250)
                .start();
            
            // 设置内容行背景透明以显示渐变
            itemRow.setBackgroundColor(Color.TRANSPARENT);
        } else {
            // 关闭状态：隐藏渐变
            gradientView.animate()
                .alpha(0f)
                .setDuration(250)
                .withEndAction(() -> {
                    gradientView.setVisibility(View.GONE);
                    // 恢复暗色背景
                    itemRow.setBackgroundColor(COLOR_BG_DARK);
                })
                .start();
        }
    }

    // 启动文字动画
    textColorAnim.start();

    // 箭头图标切换
    if (arrowIcon != null) {
        if (currentState && whiteArrowBitmap != null) {
            arrowIcon.setImageBitmap(whiteArrowBitmap);
        } else if (!currentState && originalArrowBitmap != null) {
            arrowIcon.setImageBitmap(originalArrowBitmap);
        }
    }
}
    
    // 新增方法：处理旧的TextView动画
private void handleOldTextViewAnimation(final TextView textView, boolean currentState) {
    // 文字颜色动画
    int currentTextColor = textView.getCurrentTextColor();
    int targetTextColor = currentState ? Color.WHITE : 0xFFB7B7B7;
    
    ValueAnimator textColorAnim = ValueAnimator.ofArgb(currentTextColor, targetTextColor);
    textColorAnim.setDuration(ANIM_DURATION);
    textColorAnim.addUpdateListener(
        animation -> textView.setTextColor((int) animation.getAnimatedValue()));
    textColorAnim.start();
}

    private void toggleExpandPanel(final LinearLayout item, String functionName) {
        final LinearLayout expandPanel = (LinearLayout) item.getChildAt(1);
        if (expandPanel == null) {
            Log.e("TestUi2", "扩展面板为空");
            return;
        }

        // 获取itemContainer和itemRow
        FrameLayout itemContainer = (FrameLayout) item.getChildAt(0);
        LinearLayout itemRow = (LinearLayout) itemContainer.getChildAt(1);

        ImageView arrowIcon = itemRow.findViewWithTag("arrow_icon");
        TextView functionTextView = itemRow.findViewWithTag(functionName);
        if (arrowIcon == null || functionTextView == null) {
            Log.e("TestUi2", "箭头图标或功能文本视图为空");
            return;
        }

        boolean isFunctionEnabled = functionStates.getOrDefault(functionName, false);
        boolean isExpanded = expandPanel.getVisibility() == View.VISIBLE;

        float fromDegree = isExpanded ? 180f : 0f;
        float toDegree = isExpanded ? 0f : 180f;

        RotateAnimation rotateAnim = new RotateAnimation(
            fromDegree, toDegree,
            Animation.RELATIVE_TO_SELF, 0.5f,
            Animation.RELATIVE_TO_SELF, 0.5f
        );
        rotateAnim.setDuration(ANIM_DURATION);
        rotateAnim.setFillAfter(true);
        arrowIcon.startAnimation(rotateAnim);

        // 根据功能类型设置不同的高度
        int targetHeight;
        if ("HitBox".equals(functionName)) {
            // HitBox功能需要更多空间显示滑块和选项区
            targetHeight = dpToPx(550) / 3; // 增加高度以容纳所有滑块和选项区
        } else {
            targetHeight = dpToPx(EXPAND_PANEL_HEIGHT) / 3; // 默认高度
        }

        ValueAnimator heightAnim = ValueAnimator.ofInt(isExpanded ? targetHeight : 0, isExpanded ? 0 : targetHeight);
        heightAnim.setDuration(ANIM_DURATION);

        heightAnim.addUpdateListener(animation -> {
            int height = (int) animation.getAnimatedValue();
            ViewGroup.LayoutParams panelParams = expandPanel.getLayoutParams();
            panelParams.height = height;
            expandPanel.setLayoutParams(panelParams);

            ViewGroup.LayoutParams itemParams = item.getLayoutParams();
            itemParams.height = dpToPx(FUNCTION_ITEM_HEIGHT) / 3 + height;
            item.setLayoutParams(itemParams);
        });

        heightAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationStart(Animator animation) {
                if (!isExpanded) {
                    expandPanel.setVisibility(View.VISIBLE);
                    // 移除默认的内容添加，因为HitBox已经有自定义内容
                    if (expandPanel.getChildCount() == 0 && !"HitBox".equals(functionName)) {
                        TextView content = new TextView(activity);
                        content.setText(functionName + " 设置选项");
                        content.setTextColor(Color.WHITE);
                        content.setTextSize(12);
                        try {
                            FontManager.setFont(content, FONT_TENACITY);
                        } catch (Exception e) {
                            Log.e("TestUi5", "扩展面板字体应用失败: " + e.getMessage());
                        }
                        expandPanel.addView(content);
                    }
                }
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (isExpanded) {
                    expandPanel.setVisibility(View.GONE);
                }
                if (arrowIcon != null && originalArrowBitmap != null && whiteArrowBitmap != null) {
                    arrowIcon.setImageBitmap(isFunctionEnabled ? whiteArrowBitmap : originalArrowBitmap);
                }
            }
        });

        heightAnim.start();
    }

    // 创建带渐变效果的拖拽区域
    private FrameLayout createDragAreaWithGradient() {
        int dragAreaHeightPx = dpToPx(DRAG_AREA_HEIGHT) / 3;
        
        // 创建容器
        FrameLayout dragContainer = new FrameLayout(activity);
        dragContainer.setLayoutParams(
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 
                dragAreaHeightPx));

        // 预创建渐变视图
        UiColorModule.TextureGradientView gradientView = new UiColorModule.TextureGradientView(
            activity, UiColorModule.TYPE_DRAG_AREA);
        gradientView.setLayoutParams(new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT));
        gradientView.setTag("drag_gradient");
        
        // 确保渐变层不拦截点击事件
        gradientView.setClickable(false);
        gradientView.setFocusable(false);
        gradientView.setFocusableInTouchMode(false);
        gradientView.setOnTouchListener((v, event) -> false);

        // 创建内容布局
        dragAreaContent = new LinearLayout(activity);
        dragAreaContent.setOrientation(LinearLayout.HORIZONTAL);
        dragAreaContent.setGravity(Gravity.CENTER);
        dragAreaContent.setLayoutParams(new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT));
        
        // 设置默认背景色（在渐变加载前显示）
        dragAreaContent.setBackgroundColor(COLOR_DRAG_AREA);

        // 创建水平布局来容纳Player文字和图标
        LinearLayout dragTextLayout = new LinearLayout(activity);
        dragTextLayout.setOrientation(LinearLayout.HORIZONTAL);
        dragTextLayout.setGravity(Gravity.CENTER);

        // Player文字
        TextView dragText = new TextView(activity);
        dragText.setText("Combat ");
        dragText.setTextColor(COLOR_TEXT_WHITE);
        dragText.setTextSize(16);
        FontManager.setFont(dragText, FONT_TENACITY_BOLD);

        // 图标文字（a）
        TextView iconText = new TextView(activity);
        iconText.setText("c");
        iconText.setTextColor(COLOR_TEXT_WHITE);
        iconText.setTextSize(16);
        FontManager.setFont(iconText, FONT_ICON);

        // 添加到水平布局
        dragTextLayout.addView(dragText);
        dragTextLayout.addView(iconText);
        dragAreaContent.addView(dragTextLayout);

        // 将渐变层和内容层添加到容器
        dragContainer.addView(gradientView); // 渐变层在底层
        dragContainer.addView(dragAreaContent); // 内容层在上层

        // 延迟应用拖拽区域渐变效果
        dragContainer.post(new Runnable() {
            @Override
            public void run() {
                try {
                    if (gradientView.getWidth() > 0 && gradientView.getHeight() > 0) {
                        // 渐变视图可用后，将内容层背景设为透明以显示渐变
                        dragAreaContent.setBackgroundColor(Color.TRANSPARENT);
                    } else {
                        dragContainer.post(this);
                    }
                } catch (Exception e) {
                    Log.e("TestUi5", "拖拽区域渐变加载失败: " + e.getMessage());
                }
            }
        });

        return dragContainer;
    }

    private void addHitBoxSliders(LinearLayout expandPanel) {
        int sliderWidthPx = dpToPx(450) / 3;
        int sliderContainerHeightPx = dpToPx(SLIDER_CONTAINER_HEIGHT) / 3;
        int trackHeightPx = dpToPx(30) / 3;
        int thumbSizePx = dpToPx(40) / 3;
            
        // 添加悬浮按钮开关
        hitBoxKeybindSwitch = T5KB1KeybindSwitch.addKeybindSwitch(activity, expandPanel, this);
        
        // 设置双向状态同步监听器
        hitBoxKeybindSwitch.setOnButtonStateChangeListener(new T5KB1KeybindSwitch.OnButtonStateChangeListener() {
            @Override
            public void onButtonStateChanged(boolean active) {
                Log.d("TestUi5", "悬浮按钮状态改变，同步到功能栏: " + active);
                
                // 使用防循环的方法设置功能状态
                setHitBoxEnabled(active);
            }
        });
        
        // X 轴滑块
        addSingleSlider(expandPanel, "X:", currentX, sliderWidthPx, sliderContainerHeightPx, 
                       trackHeightPx, thumbSizePx, new ValueUpdateListener() {
            @Override
            public void onValueUpdate(float value) {
                currentX = value;
                Log.d("HitBox", "X轴值更新: " + value);
                if (functionStates.getOrDefault("HitBox", false)) {
                    HitBoxNative.setOldChainTarget(value);
                    Log.d("HitBox", "实时更新 X 轴碰撞箱: " + value);
                }
            }
        });

        // Y 轴滑块  
        addSingleSlider(expandPanel, "Y:", currentY, sliderWidthPx, sliderContainerHeightPx,
                       trackHeightPx, thumbSizePx, new ValueUpdateListener() {
            @Override
            public void onValueUpdate(float value) {
                currentY = value;
                Log.d("HitBox", "Y轴值更新: " + value);
                if (functionStates.getOrDefault("HitBox", false)) {
                    HitBoxNative.setNewChainTarget(value);
                    Log.d("HitBox", "实时更新 Y 轴碰撞箱: " + value);
                }
            }
        });

        // Range 滑块
        addSingleSlider(expandPanel, "Range:", currentRange, sliderWidthPx, sliderContainerHeightPx,
                       trackHeightPx, thumbSizePx, new ValueUpdateListener() {
            @Override
            public void onValueUpdate(float value) {
                currentRange = value;
                Log.d("HitBox", "Range值更新: " + value);
                if (functionStates.getOrDefault("HitBox", false)) {
                    HitBoxNative.setDetectionDistance(value);
                    Log.d("HitBox", "实时更新碰撞箱范围: X=" + currentX + ", Y=" + currentY);
                }
            }
        });
        
        // 初始化同步状态
        boolean initialHitBoxState = functionStates.getOrDefault("HitBox", false);
        hitBoxKeybindSwitch.setButtonActiveInternal(initialHitBoxState);
    }

    /**
     * 设置HitBox功能状态（外部调用，完全防循环）
     */
   public void setHitBoxEnabled(boolean enabled) {
    activity.runOnUiThread(() -> {
        boolean currentState = functionStates.getOrDefault("HitBox", false);
        if (currentState == enabled) {
            return; // 状态相同，避免不必要的更新
        }
        
        LinearLayout contentArea = (LinearLayout) contentScrollView.getChildAt(0);
        for (int i = 0; i < contentArea.getChildCount(); i++) {
            View item = contentArea.getChildAt(i);
            if (item instanceof ViewGroup) {
                ViewGroup itemGroup = (ViewGroup) item;
                if (itemGroup.getChildCount() > 0) {
                    // 第一个子视图现在是 FrameLayout (itemContainer)
                    View firstChild = itemGroup.getChildAt(0);
                    if (firstChild instanceof FrameLayout) {
                        FrameLayout itemContainer = (FrameLayout) firstChild;
                        // 从 FrameLayout 中获取内容行 (第二个子视图)
                        if (itemContainer.getChildCount() > 1) {
                            View secondChild = itemContainer.getChildAt(1);
                            if (secondChild instanceof LinearLayout) {
                                LinearLayout itemRow = (LinearLayout) secondChild;
                                TextView functionTextView = itemRow.findViewWithTag("abc");

                                if (functionTextView != null 
                                        && "HitBox".equals(functionTextView.getText().toString())) {
                                    
                                    // 更新状态
                                    functionStates.put("HitBox", enabled);
                                    
                                    // 更新UI - 传递 FrameLayout 而不是 LinearLayout
                                    animateFunctionItemBackground(itemContainer, "HitBox");
                                    
                                    // 处理功能逻辑
                                    handleHitBoxToggle(enabled);
                                    
                                    // 同步悬浮按钮状态（使用无回调版本）
                                    if (hitBoxKeybindSwitch != null) {
                                        hitBoxKeybindSwitch.setButtonActiveInternal(enabled);
                                        Log.d("TestUi5", "HitBox功能状态同步到悬浮按钮: " + enabled);
                                    }
                                    
                                    break;
                                }
                            }
                        }
                    }
                }
            }
        }
    });
}

    /**
     * 处理HitBox功能切换（分离逻辑处理）
     */
    private void handleHitBoxToggle(boolean isEnabled) {
        if (isEnabled) {
            // 启用 HitBox 时设置当前滑块值并启动自动修改
            try {
                HitBoxNative.setHitboxTargets(currentX, currentY);
                HitBoxNative.startAutoModify();
                isAutoModifyRunning = true;
                Log.d("HitBox", "HitBox 已启用，自动修改已启动，设置值: X=" + currentX + ", Y=" + currentY);
            } catch (Exception e) {
                Log.e("HitBox", "启用 HitBox 失败: " + e.getMessage());
            }
        } else {
            // 禁用 HitBox 时停止自动修改
            try {
                HitBoxNative.stopAutoModify();
                isAutoModifyRunning = false;
                Log.d("HitBox", "HitBox 已禁用，自动修改已停止");
            } catch (Exception e) {
                Log.e("HitBox", "禁用 HitBox 失败: " + e.getMessage());
            }
        }
        
        // 调用DynamicIsland显示动画
        DynamicIsland.showWatermarkAnimation(isEnabled, "HitBox");
    }

    /**
     * 获取HitBox功能当前状态
     */
    public boolean isHitBoxEnabled() {
        return functionStates.getOrDefault("HitBox", false);
    }

    /**
     * 同步所有功能状态到悬浮按钮（用于初始化）
     */
    public void syncAllStatesToKeybinds() {
        if (hitBoxKeybindSwitch != null) {
            boolean hitBoxState = functionStates.getOrDefault("HitBox", false);
            hitBoxKeybindSwitch.setButtonActiveInternal(hitBoxState);
            Log.d("TestUi5", "初始化同步HitBox状态到悬浮按钮: " + hitBoxState);
        }
    }

   // 添加更新HitBox项目UI的方法
private void updateHitBoxItemUI(boolean active) {
    // 找到HitBox功能项
    for (int i = 0; i < contentScrollView.getChildCount(); i++) {
        View child = contentScrollView.getChildAt(i);
        if (child instanceof LinearLayout) {
            LinearLayout finalContainer = (LinearLayout) child;
            // 第一个子视图是 FrameLayout (itemContainer)
            View firstChild = finalContainer.getChildAt(0);
            if (firstChild instanceof FrameLayout) {
                FrameLayout itemContainer = (FrameLayout) firstChild;
                // 从 FrameLayout 中获取内容行 (第二个子视图)
                if (itemContainer.getChildCount() > 1) {
                    View secondChild = itemContainer.getChildAt(1);
                    if (secondChild instanceof LinearLayout) {
                        LinearLayout itemRow = (LinearLayout) secondChild;
                        View switchArea = itemRow.getChildAt(0);
                        if (switchArea instanceof LinearLayout) {
                            TextView itemText = (TextView) ((LinearLayout) switchArea).getChildAt(0);
                            if (itemText != null && "HitBox".equals(itemText.getText().toString())) {
                                // 更新功能项UI - 传递 FrameLayout
                                animateFunctionItemBackground(itemContainer, "HitBox");
                                break;
                            }
                        }
                    }
                }
            }
        }
    }
}

    private void addSingleSlider(LinearLayout parent, String label, float initialValue, 
                               int sliderWidth, int containerHeight, int trackHeight, 
                               int thumbSize, ValueUpdateListener listener) {
        
        Log.d("TestUi5", "创建滑块: " + label);

        // 标签布局
        LinearLayout labelLayout = new LinearLayout(activity);
        labelLayout.setOrientation(LinearLayout.HORIZONTAL);
        labelLayout.setLayoutParams(
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));
        labelLayout.setPadding(0, 0, 0, dpToPx(10) / 3);

        TextView sliderLabel = new TextView(activity);
        sliderLabel.setText(label);
        sliderLabel.setTextColor(COLOR_TEXT_WHITE);
        sliderLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        labelLayout.addView(sliderLabel);

        final TextView valueText = new TextView(activity);
        valueText.setText(String.format("%.2f", initialValue)); // 格式化显示初始值
        valueText.setTextColor(COLOR_TEXT_WHITE);
        valueText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        valueText.setPadding(dpToPx(10) / 3, 0, 0, 0);
        labelLayout.addView(valueText);

        parent.addView(labelLayout);

        // 滑轨容器
        FrameLayout sliderContainer = new FrameLayout(activity);
        LinearLayout.LayoutParams containerParams =
                new LinearLayout.LayoutParams(sliderWidth, containerHeight);
        containerParams.gravity = Gravity.CENTER_HORIZONTAL;
        sliderContainer.setLayoutParams(containerParams);
        sliderContainer.setClipChildren(false);

        // 背景轨道
        FrameLayout backgroundTrack = new FrameLayout(activity);
        FrameLayout.LayoutParams trackParams =
                new FrameLayout.LayoutParams(sliderWidth, trackHeight);
        trackParams.gravity = Gravity.CENTER_VERTICAL;
        backgroundTrack.setLayoutParams(trackParams);
        
        // 设置背景轨道的圆角和颜色
        com.google.android.material.shape.MaterialShapeDrawable bgDrawable = new com.google.android.material.shape.MaterialShapeDrawable();
        bgDrawable.setFillColor(ColorStateList.valueOf(COLOR_TRACK_DEFAULT));
        bgDrawable.setShapeAppearanceModel(
                com.google.android.material.shape.ShapeAppearanceModel.builder()
                        .setAllCorners(com.google.android.material.shape.CornerFamily.ROUNDED, dpToPx(25) / 3)
                        .build());
        backgroundTrack.setBackground(bgDrawable);

        // 前景轨道
        final FrameLayout foregroundTrack = new FrameLayout(activity);
        FrameLayout.LayoutParams foregroundParams =
                new FrameLayout.LayoutParams(0, trackHeight);
        foregroundParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        foregroundTrack.setLayoutParams(foregroundParams);
        
        foregroundTrack.setClipToOutline(true);
        foregroundTrack.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dpToPx(25) / 3);
            }
        });
        
        UiColorModule.applyForegroundTrackGradient(foregroundTrack);

        // 滑块
        final View sliderThumb = new View(activity);
        FrameLayout.LayoutParams thumbParams =
                new FrameLayout.LayoutParams(thumbSize, thumbSize);
        thumbParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        sliderThumb.setLayoutParams(thumbParams);
        sliderThumb.setBackgroundResource(android.R.drawable.presence_online);
        sliderThumb.setBackgroundTintList(ColorStateList.valueOf(Color.WHITE));
        sliderThumb.setElevation(dpToPx(16) / 3);

        sliderContainer.addView(backgroundTrack);
        sliderContainer.addView(foregroundTrack);
        sliderContainer.addView(sliderThumb);
        parent.addView(sliderContainer);

        sliderContainer.post(
                () -> {
                    int width = sliderContainer.getWidth();
                    initSliderPosition(
                            sliderThumb,
                            foregroundTrack,
                            initialValue,
                            minValue,
                            maxValue,
                            width);
                });

        setupSliderTouchListener(
                sliderContainer,
                sliderThumb,
                foregroundTrack,
                initialValue,
                minValue,
                maxValue,
                valueText,
                listener,
                1.0f);
    }

    // 修改 handleFunctionClick 方法，添加悬浮按钮状态同步
    private void handleFunctionClick(String functionName, boolean isEnabled) {
        Log.d("Function", functionName + " " + (isEnabled ? "启用" : "禁用"));
        
        // 特别处理 HitBox 功能
        if ("HitBox".equals(functionName)) {
            handleHitBoxToggle(isEnabled);
            
            // 同步悬浮按钮状态（使用无回调版本）
            if (hitBoxKeybindSwitch != null) {
                hitBoxKeybindSwitch.setButtonActiveInternal(isEnabled);
                Log.d("TestUi5", "HitBox功能状态同步到悬浮按钮: " + isEnabled);
            }
        }
        
        // 调用DynamicIsland显示动画
        DynamicIsland.showWatermarkAnimation(isEnabled, functionName);
    }

    private void setupDragListener() {
        dragArea.setOnTouchListener(new View.OnTouchListener() {
            private int initialX;
            private int initialY;
            private float initialTouchX;
            private float initialTouchY;
            
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = layoutParams.x;
                        initialY = layoutParams.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        layoutParams.x = initialX + (int)(event.getRawX() - initialTouchX);
                        layoutParams.y = initialY + (int)(event.getRawY() - initialTouchY);
                        windowManager.updateViewLayout(mainContainer, layoutParams);
                        return true;

                    case MotionEvent.ACTION_UP:
                        if (SystemClock.uptimeMillis() - lastActionTime >= ACTION_DELAY_MS && 
                            Math.abs(event.getRawX() - initialTouchX) < clickThresholdPx && 
                            Math.abs(event.getRawY() - initialTouchY) < clickThresholdPx) {
                            toggleCollapse();
                            lastActionTime = SystemClock.uptimeMillis();
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private void collapse() {
        int borderWidthPx = dpToPx(BORDER_WIDTH) / 3;
        int dragAreaHeightPx = dpToPx(DRAG_AREA_HEIGHT) / 3;
        int collapsedHeight = dragAreaHeightPx + (borderWidthPx * 2);
        collapsedHeight = Math.max(collapsedHeight, dragAreaHeightPx + borderWidthPx * 2);
        
        ValueAnimator animator = ValueAnimator.ofInt(layoutParams.height, collapsedHeight);
        animator.addUpdateListener(
            animation -> {
                layoutParams.height = (int) animation.getAnimatedValue();
                windowManager.updateViewLayout(mainContainer, layoutParams);
            });
        animator.setDuration(ANIM_DURATION).start();
        isCollapsed = true;
    }

    private void expand() {
        int borderWidthPx = dpToPx(BORDER_WIDTH) / 3;
        int mainContainerHeightPx = dpToPx(MAIN_CONTAINER_HEIGHT) / 3;
        int expandedHeight = mainContainerHeightPx + (borderWidthPx * 2);
        
        ValueAnimator animator = ValueAnimator.ofInt(layoutParams.height, expandedHeight);
        animator.addUpdateListener(
            animation -> {
                layoutParams.height = (int) animation.getAnimatedValue();
                windowManager.updateViewLayout(mainContainer, layoutParams);
            });
        animator.setDuration(ANIM_DURATION).start();
        isCollapsed = false;
    }

    private void toggleCollapse() {
        if (isCollapsed) {
            expand();
        } else {
            collapse();
        }
    }

    public void toggleVisibility() {
        long now = SystemClock.uptimeMillis();
        if (now - lastActionTime >= ACTION_DELAY_MS) {
            activity.runOnUiThread(
                () -> {
                    if (isShowing) {
                        startDismissAnimation();
                    } else {
                        startShowAnimation();
                    }
                });
            lastActionTime = now;
        }
    }

    // 使用 Lambda 表达式更简洁
    private void startShowAnimation() {
        animationManager.showFromCenter(mainContainer, layoutParams, animationResult -> {
            isShowing = true;
        });
    }

    private void startDismissAnimation() {
        animationManager.hideToCenter(mainContainer, layoutParams, animationResult -> {
            isShowing = false;
            try {
                if (mainContainer.getParent() != null) {
                    windowManager.removeView(mainContainer);
                }
            } catch (Exception e) {
                Log.e("SimpleUi", "移除视图错误: " + e.getMessage(), e);
            }
        });
    }

  
@Override
public void show() {
    if (activity == null || isShowing) {
        return;
    }
    
    activity.runOnUiThread(() -> {
        // 如果窗口未添加，先添加到 WindowManager
        if (mainContainer.getParent() == null) {
            if (layoutParams == null) {
                createLayoutParams();
            }
            try {
                windowManager.addView(mainContainer, layoutParams);
            } catch (Exception e) {
                return;
            }
        }
        
        // 确保窗口可见
        mainContainer.setVisibility(View.VISIBLE);
        
        // 执行显示动画
        animationManager.showFromCenter(mainContainer, layoutParams, animationResult -> {
            isShowing = true;
        });
    });
}

@Override
public void hide() {
    if (activity == null || !isShowing) {
        return;
    }
    
    activity.runOnUiThread(() -> {
        // 执行隐藏动画
        animationManager.hideToCenter(mainContainer, layoutParams, animationResult -> {
            isShowing = false;
            // 注意：这里只是隐藏，不移除窗口
            mainContainer.setVisibility(View.GONE);
        });
    });
}
    
    @Override
    public boolean isShowing() {
        return isShowing;
    }

    /**
     * 实现 LanguageUpdateCallback 接口的方法
     * 当语言切换时被调用
     */
    @Override
    public void updateAllFunctionTexts() {
        activity.runOnUiThread(() -> {
            if (contentArea == null) return;
            
            // 遍历所有功能项
            for (int i = 0; i < contentArea.getChildCount(); i++) {
                View child = contentArea.getChildAt(i);
                if (child instanceof LinearLayout) {
                    LinearLayout item = (LinearLayout) child;
                    FrameLayout itemContainer = (FrameLayout) item.getChildAt(0);
                    if (itemContainer != null) {
                        LinearLayout itemRow = (LinearLayout) itemContainer.getChildAt(1);
                        if (itemRow != null) {
                            // 获取功能名称并更新文本
                            for (String functionName : FUNCTION_NAMES) {
                                TextView textView = (TextView) itemRow.findViewWithTag(functionName);
                                if (textView != null) {
                                    String newText = languageChg.getFunctionText(functionName);
                                    textView.setText(newText);
                                    break; // 找到后跳出循环
                                }
                            }
                        }
                    }
                }
            }
        });
    }

    public void destroy() {
        // 注销UI实例
        LanguageChg.unregisterUI(this);
        
        // 从UISyncManager中注销
        uiSyncManager.unregisterUI(this);
        
        try {
            if (mainContainer.getParent() != null) {
                windowManager.removeView(mainContainer);
            }
        } catch (Exception e) {
            Log.e("SimpleUi", "销毁视图错误: " + e.getMessage(), e);
        }
    }

    // ==================== 内嵌的 T5KB1KeybindSwitch 类 ====================
    
    /**
     * 内嵌的悬浮按钮开关类
     */
    public static class T5KB1KeybindSwitch extends LinearLayout {
        private static final String TAG = "T5KB1KeybindSwitch";
        private static final int COLOR_BG_DARK = 0xFF222222;
        private static final int COLOR_DRAG_AREA = 0xFF64B5F6;
        private static final int COLOR_TEXT_WHITE = Color.rgb(245, 245, 245);
        private static final int COLOR_TRACK_DEFAULT = 0xFF444444; // 黑灰色背景
        
        private FrameLayout switchTrack; // 改为 FrameLayout 类型
        private View switchThumb;
        private boolean isEnabled = false;
        private ValueAnimator colorAnimator;
        private ValueAnimator positionAnimator;
        private ValueAnimator alphaAnimator;
        
        private FrameLayout floatingButton;
        private TextView dvdText;
        private GradientDrawable buttonBackground;
        private GradientDrawable trackBackground;
        private GradientDrawable thumbBackground;
        private boolean isButtonActive = false;
        private float initialX, initialY;
        private float initialTouchX, initialTouchY;
        
        // 渐变相关
        private boolean hasGradientApplied = false;
        
        private TestUi5 testUi5;
        private WindowManager windowManager;
        private WindowManager.LayoutParams floatingButtonParams;
        
        // 在类变量区域添加回调接口
        public interface OnButtonStateChangeListener {
            void onButtonStateChanged(boolean active);
        }

        private OnButtonStateChangeListener stateChangeListener;

        // 添加设置监听器的方法
        public void setOnButtonStateChangeListener(OnButtonStateChangeListener listener) {
            this.stateChangeListener = listener;
        }
        
        public T5KB1KeybindSwitch(Context context) { 
            super(context); 
            init(); 
        }
        
        public T5KB1KeybindSwitch(Context context, @Nullable AttributeSet attrs) { 
            super(context, attrs); 
            init(); 
        }
        
        public T5KB1KeybindSwitch(Context context, @Nullable AttributeSet attrs, int defStyleAttr) { 
            super(context, attrs, defStyleAttr); 
            init(); 
        }
        
        public void settestUi5(TestUi5 testUi5) {
            this.testUi5 = testUi5;
            Log.d(TAG, "testUi5 instance set");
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
            keybindLabel.setText("KeyBind");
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
            
            // 轨道 - 使用FrameLayout以容纳渐变
            switchTrack = new FrameLayout(getContext());
            trackBackground = new GradientDrawable();
            trackBackground.setColor(COLOR_TRACK_DEFAULT); // 默认黑灰色背景
            trackBackground.setCornerRadius(dpToPx(20));
            switchTrack.setBackground(trackBackground);
            
            // 设置圆角裁剪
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
            
            // 应用渐变效果
            applyTrackGradient();
            
            // 滑块 - 使用GradientDrawable和视图裁剪
            switchThumb = new View(getContext());
            thumbBackground = new GradientDrawable();
            thumbBackground.setColor(Color.WHITE);
            thumbBackground.setCornerRadius(dpToPx(7));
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
            
            // 确保初始背景设置完成
            getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                @Override
                public void onGlobalLayout() {
                    getViewTreeObserver().removeOnGlobalLayoutListener(this);
                    // 确保滑轨初始背景是黑灰色
                    trackBackground.setColor(COLOR_TRACK_DEFAULT);
                    switchTrack.setBackground(trackBackground);
                    Log.d(TAG, "确保滑轨初始背景设置为黑灰色");
                }
            });
            
            Log.d(TAG, "T5KB1KeybindSwitch initialized with gradient support");
        }
        
        /**
         * 为滑轨应用渐变效果
         */
        private void applyTrackGradient() {
            if (switchTrack != null && !hasGradientApplied) {
                Log.d(TAG, "为滑轨应用渐变效果");
                
                // 确保初始背景是黑灰色
                trackBackground.setColor(COLOR_TRACK_DEFAULT);
                switchTrack.setBackground(trackBackground);
                
                // 使用UiColorModule的方法应用渐变
                UiColorModule.applyForegroundTrackGradient(switchTrack);
                hasGradientApplied = true;
                
                // 初始状态设置为透明（关闭状态），但保持黑灰色背景
                if (switchTrack.getChildCount() > 0) {
                    View gradientView = switchTrack.getChildAt(0);
                    gradientView.setAlpha(0f);
                }
                
                // 再次确保背景是黑灰色
                trackBackground.setColor(COLOR_TRACK_DEFAULT);
                switchTrack.setBackground(trackBackground);
            }
        }
        
        private void initFloatingButton() {
        // 创建浮动按钮容器
        floatingButton = new FrameLayout(getContext());
        
        // 先创建并配置文本视图以测量文字尺寸
        dvdText = new TextView(getContext());
        dvdText.setText("Hitbox");
        dvdText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        dvdText.setTextColor(COLOR_TEXT_WHITE);
        dvdText.setGravity(Gravity.CENTER);
        
        // 测量文本的宽高
        dvdText.measure(0, 0);
        int textWidth = dvdText.getMeasuredWidth();
        int textHeight = dvdText.getMeasuredHeight();
        
        // 设置WindowManager参数 - 自适应文字大小，向外2px空白
        floatingButtonParams = new WindowManager.LayoutParams(
                textWidth + dpToPx(8),  // 左右各2px = 4px
                textHeight + dpToPx(6), // 上下各2px = 4px
                WindowManager.LayoutParams.TYPE_APPLICATION,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | 
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH |
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS |
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
        );
        floatingButtonParams.gravity = Gravity.TOP | Gravity.START;
        floatingButtonParams.x = dpToPx(20);
        floatingButtonParams.y = dpToPx(20);
        
        // 使用GradientDrawable实现圆角和细边框效果
        buttonBackground = new GradientDrawable();
        buttonBackground.setColor(Color.BLACK);
        buttonBackground.setCornerRadius(dpToPx(5));
        buttonBackground.setStroke(dpToPx(0.8f), COLOR_TEXT_WHITE); // 更细的边框
        floatingButton.setBackground(buttonBackground);
        
        // 使用视图裁剪实现圆角
        floatingButton.setClipToOutline(true);
        floatingButton.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dpToPx(5));
            }
        });
        
        // 添加DVD水印文字
        FrameLayout.LayoutParams textParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        textParams.gravity = Gravity.CENTER;
        floatingButton.addView(dvdText, textParams);
        
        // 设置点击事件
        floatingButton.setOnClickListener(v -> {
            // 只有在启用状态下才响应点击
            if (isEnabled) {
                // 直接切换状态并触发回调
                setButtonActive(!isButtonActive);
                
                Log.d(TAG, "Floating button clicked, active: " + isButtonActive);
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
        
        public void syncButtonState(boolean active) {
            if (isButtonActive != active) {
                isButtonActive = active;
                animateButtonStateVisual(active);
            }
        }
        
        private int getScreenWidth() {
            return getResources().getDisplayMetrics().widthPixels;
        }
        
        private int getScreenHeight() {
            return getResources().getDisplayMetrics().heightPixels;
        }
        
        /**
         * 内部状态设置方法（不触发回调，用于避免循环调用）
         */
        public void setButtonActiveInternal(boolean active) {
            if (floatingButton == null || dvdText == null) return;
            
            // 如果状态没有变化，直接返回
            if (isButtonActive == active) return;
            
            // 更新内部状态
            isButtonActive = active;
            
            // 仅执行UI动画，不触发回调
            animateButtonStateVisual(active);
            
            Log.d(TAG, "Button active state set internally: " + active);
        }

        /**
         * 公开的状态设置方法（会触发回调）
         */
        public void setButtonActive(boolean active) {
            if (floatingButton == null || dvdText == null) return;
            
            // 如果状态没有变化，直接返回
            if (isButtonActive == active) return;
            
            // 更新内部状态
            isButtonActive = active;
            
            // 执行UI动画
            animateButtonStateVisual(active);
            
            // 通知状态改变（触发双向同步）
            if (stateChangeListener != null) {
                stateChangeListener.onButtonStateChanged(active);
            }
            
            Log.d(TAG, "Button active state set with callback: " + active);
        }
        
        /**
         * 仅执行视觉动画，不触发状态回调
         */
        private void animateButtonStateVisual(boolean active) {
            int targetBorderColor = active ? COLOR_DRAG_AREA : COLOR_TEXT_WHITE;
            int targetTextColor = active ? COLOR_DRAG_AREA : COLOR_TEXT_WHITE;

            ValueAnimator borderAnim = ValueAnimator.ofArgb(currentStrokeColor, targetBorderColor);
            borderAnim.setDuration(300);
            borderAnim.addUpdateListener(animation -> {
                currentStrokeColor = (int) animation.getAnimatedValue();
                buttonBackground.setStroke(dpToPx(0.8f), currentStrokeColor);
                floatingButton.invalidate();
            });

            ValueAnimator textAnim = ValueAnimator.ofArgb(dvdText.getCurrentTextColor(), targetTextColor);
            textAnim.setDuration(300);
            textAnim.addUpdateListener(animation -> {
                dvdText.setTextColor((int) animation.getAnimatedValue());
            });

            borderAnim.start();
            textAnim.start();
        }
        
        /**
         * 获取当前按钮激活状态
         */
        public boolean isButtonActive() {
            return isButtonActive;
        }
        
        private int dpToPx(float dp) {
            return (int) TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP,
                    dp,
                    getResources().getDisplayMetrics()
            );
        }
        
        // 修改 toggle() 方法，添加状态同步
        public void toggle() {
            Log.d(TAG, "Toggle keybind: " + !isEnabled);
            isEnabled = !isEnabled;
            animateSwitch(isEnabled);
            
            if (isEnabled) {
                // 确保渐变已应用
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
                    animateButtonStateVisual(false);
                    // 通知状态改变
                    if (stateChangeListener != null) {
                        stateChangeListener.onButtonStateChanged(false);
                    }
                }
                
                // 关闭时重置滑轨渐变透明度，并确保背景是黑灰色
                if (hasGradientApplied && switchTrack != null && switchTrack.getChildCount() > 0) {
                    View gradientView = switchTrack.getChildAt(0);
                    gradientView.setAlpha(0f);
                    // 强制设置背景为黑灰色
                    trackBackground.setColor(COLOR_TRACK_DEFAULT);
                    switchTrack.setBackground(trackBackground);
                }
            }
        }
        
        private void animateSwitch(boolean enabled) {
            if (colorAnimator != null) colorAnimator.cancel();
            if (positionAnimator != null) positionAnimator.cancel();
            if (alphaAnimator != null) alphaAnimator.cancel();
            
            // 使用渐变视图的透明度动画
            if (hasGradientApplied && switchTrack != null && switchTrack.getChildCount() > 0) {
                final View gradientView = switchTrack.getChildAt(0);
                
                alphaAnimator = ValueAnimator.ofFloat(gradientView.getAlpha(), enabled ? 1f : 0f);
                alphaAnimator.setDuration(300);
                alphaAnimator.addUpdateListener(anim -> {
                    float alpha = (float) anim.getAnimatedValue();
                    gradientView.setAlpha(alpha);
                    
                    // 根据状态设置背景色
                    if (enabled) {
                        // 启用状态：当渐变完全显示时背景透明
                        if (alpha > 0.9f) {
                            trackBackground.setColor(Color.TRANSPARENT);
                        } else {
                            // 过渡期间保持黑灰色背景
                            trackBackground.setColor(COLOR_TRACK_DEFAULT);
                        }
                    } else {
                        // 关闭状态：始终显示黑灰色背景
                        trackBackground.setColor(COLOR_TRACK_DEFAULT);
                    }
                    // 确保背景设置生效
                    switchTrack.setBackground(trackBackground);
                });
                
                alphaAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(android.animation.Animator animation) {
                        // 动画结束时确保背景正确
                        if (!enabled) {
                            trackBackground.setColor(COLOR_TRACK_DEFAULT);
                            switchTrack.setBackground(trackBackground);
                        }
                    }
                });
                
                alphaAnimator.start();
            } else {
                // 回退到原来的颜色动画
                int currentColor = trackBackground.getColor().getDefaultColor();
                colorAnimator = ValueAnimator.ofObject(
                        new ArgbEvaluator(),
                        currentColor,
                        enabled ? COLOR_DRAG_AREA : COLOR_TRACK_DEFAULT
                );
                colorAnimator.setDuration(300);
                colorAnimator.addUpdateListener(anim -> {
                    trackBackground.setColor((int) anim.getAnimatedValue());
                    switchTrack.setBackground(trackBackground);
                });
                colorAnimator.start();
            }
            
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
                    // 确保渐变已应用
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
                        animateButtonStateVisual(false);
                    }
                    
                    // 关闭时重置滑轨渐变透明度，并确保背景是黑灰色
                    if (hasGradientApplied && switchTrack != null && switchTrack.getChildCount() > 0) {
                        View gradientView = switchTrack.getChildAt(0);
                        gradientView.setAlpha(0f);
                        // 强制设置背景为黑灰色
                        trackBackground.setColor(COLOR_TRACK_DEFAULT);
                        switchTrack.setBackground(trackBackground);
                    }
                }
            }
        }

        public static T5KB1KeybindSwitch addKeybindSwitch(Context context, LinearLayout parentLayout, TestUi5 testUi5) {
            T5KB1KeybindSwitch keybindSwitch = new T5KB1KeybindSwitch(context);
            keybindSwitch.settestUi5(testUi5);
            parentLayout.addView(keybindSwitch);
            return keybindSwitch;
        }
    }
}