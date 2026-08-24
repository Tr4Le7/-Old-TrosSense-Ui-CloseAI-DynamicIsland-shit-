package com.example.xposedfloatingwindow;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Outline;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.Log;
import android.graphics.PixelFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewParent;
import android.view.View;
import android.graphics.Rect;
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
import android.widget.ImageView;
import android.view.animation.RotateAnimation;
import android.view.animation.Animation;
import android.os.Handler;
import android.os.Looper;
import java.io.InputStream;
import java.util.HashMap;

public class TestUi4 implements LanguageChg.LanguageUpdateCallback, UISyncManager.UIInterface {
    // 尺寸常量
    private static final float UI_SCALE = 0.8f; // 整体缩放比例
    private static final int UI_WIDTH = 500;
    private static final int DRAG_AREA_HEIGHT = 90;
    private static final int MAIN_CONTAINER_HEIGHT = 730;
    private static final int CORNER_RADIUS = 25;
    private static final int FUNCTION1_EXPAND_PANEL_HEIGHT = 500;
    private static final int EXPAND_PANEL_HEIGHT = 100;
    // 动画常量
    private static final int ANIM_DURATION = 300;
    
    private boolean isBorderGradientApplied = false;
    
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

    //字体
    private static final String FONT_TENACITY_BOLD = "fonts/tenacity-bold.ttf";
    private static final String FONT_TENACITY = "fonts/tenacity.ttf";
    private static final String FONT_ICON = "fonts/icon.ttf";
    
    private float currentSpeed = 2.0f; // Speed初始值
    private float currentRange = 3.0f; // Range初始值  
    private float currentCircleRange = 5.0f; // Circle Range初始值
    private float minValue = 0f; // 最小值
    private float maxValue = 10f; // 最大值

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
    private LinearLayout contentArea; // 添加contentArea引用
    private LanguageChg languageChg; // 语言切换管理器
    private UISyncManager uiSyncManager; // UI同步管理器

    private final HashMap<String, Boolean> functionStates = new HashMap<>();
    
    // 功能项名称数组
    private static final String[] FUNCTION_NAMES = {
        "AirJump", "Fly", "KeepSprint", "NoWeb",  
        "SafeWalk", "Speed", "Spider", "TargetStrafe"
    };

    private int dpToPx(int dp) {
        DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
        return (int) (dp * metrics.density * UI_SCALE); // 添加缩放因子
    }

    public TestUi4(Activity activity) {
        this.activity = activity;
        this.languageChg = LanguageChg.getInstance(); // 初始化语言管理器
        this.uiSyncManager = UISyncManager.getInstance(); // 获取UI同步管理器实例
        initFontManager();
        this.windowManager = (WindowManager) activity.getSystemService(Context.WINDOW_SERVICE);
        this.mainContainer = createMainContainer();
        this.animationManager = new WindowAnimationManager(activity); // 初始化动画管理器
        this.clickThresholdPx = CLICK_THRESHOLD_DP * activity.getResources().getDisplayMetrics().density;
        
        // 注册UI实例到语言管理器
        LanguageChg.registerUI(this);
        // 注册UI实例到同步管理器
        uiSyncManager.registerUI(this);
        
        activity.runOnUiThread(this::initView);
        setupDragListener();
    }

    private interface ValueUpdateListener {
        void onValueUpdate(float value);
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
        int x = (int) (screenWidth * 0.2);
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

        // 立即设置边框背景色作为回退，避免闪烁
        container.setBackgroundColor(COLOR_BORDER);

        FrameLayout innerContainer = new FrameLayout(activity);
        
        // 修改：内层容器使用相同的圆角，不需要减去边框宽度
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
        // 修改：内层容器充满外层容器，边框通过外层容器的背景色显示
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

            contentArea = new LinearLayout(activity);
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

    // 添加单个滑块创建方法
    private void addSingleSlider(LinearLayout parent, String label, float initialValue, 
                               int sliderWidth, int containerHeight, int trackHeight, 
                               int thumbSize, ValueUpdateListener listener) {
        
        Log.d("TestUi4", "创建滑块: " + label);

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
        bgDrawable.setFillColor(android.content.res.ColorStateList.valueOf(0xFF444444));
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
        
        // 应用渐变色
        UiColorModule.applyForegroundTrackGradient(foregroundTrack);

        // 滑块
        final View sliderThumb = new View(activity);
        FrameLayout.LayoutParams thumbParams =
                new FrameLayout.LayoutParams(thumbSize, thumbSize);
        thumbParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        sliderThumb.setLayoutParams(thumbParams);
        sliderThumb.setBackgroundResource(android.R.drawable.presence_online);
        sliderThumb.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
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

    // 为 TargetStrafe 添加滑块
    private void addTargetStrafeSliders(LinearLayout expandPanel) {
        int sliderWidthPx = dpToPx(450) / 3;
        int sliderContainerHeightPx = dpToPx(60) / 3;
        int trackHeightPx = dpToPx(30) / 3;
        int thumbSizePx = dpToPx(40) / 3;

        // Speed 滑块
        addSingleSlider(expandPanel, "Speed:", currentSpeed, sliderWidthPx, sliderContainerHeightPx, 
                       trackHeightPx, thumbSizePx, new ValueUpdateListener() {
            @Override
            public void onValueUpdate(float value) {
                currentSpeed = value;
                Log.d("TargetStrafe", "Speed值更新: " + value);
                // 这里可以添加 Speed 值的处理逻辑
            }
        });

        // Range 滑块  
        addSingleSlider(expandPanel, "Range:", currentRange, sliderWidthPx, sliderContainerHeightPx,
                       trackHeightPx, thumbSizePx, new ValueUpdateListener() {
            @Override
            public void onValueUpdate(float value) {
                currentRange = value;
                Log.d("TargetStrafe", "Range值更新: " + value);
                // 这里可以添加 Range 值的处理逻辑
            }
        });

        // Circle Range 滑块
        addSingleSlider(expandPanel, "Circle Range:", currentCircleRange, sliderWidthPx, sliderContainerHeightPx,
                       trackHeightPx, thumbSizePx, new ValueUpdateListener() {
            @Override
            public void onValueUpdate(float value) {
                currentCircleRange = value;
                Log.d("TargetStrafe", "Circle Range值更新: " + value);
                // 这里可以添加 Circle Range 值的处理逻辑
            }
        });
    }

    // 修改 createFunctionItem 方法，为 TargetStrafe 添加滑块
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
        
        // 使用LanguageChg获取当前语言的文本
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

        // 为 TargetStrafe 功能添加滑块
        if ("TargetStrafe".equals(functionName)) {
            addTargetStrafeSliders(expandPanel);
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
        TextView functionTextView = (TextView) itemRow.findViewWithTag(functionName);
        ImageView arrowIcon = itemRow.findViewWithTag("arrow_icon");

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
        TextView functionTextView = (TextView) itemRow.findViewWithTag(functionName);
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
        if ("TargetStrafe".equals(functionName)) {
            // TargetStrafe功能需要更多空间显示滑块
            targetHeight = dpToPx(800) / 3; // 增加高度以容纳所有滑块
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
                    // 移除默认的内容添加，因为TargetStrafe已经有自定义内容
                    if (expandPanel.getChildCount() == 0 && !"TargetStrafe".equals(functionName)) {
                        TextView content = new TextView(activity);
                        content.setText(functionName + " 设置选项");
                        content.setTextColor(Color.WHITE);
                        content.setTextSize(12);
                        try {
                            FontManager.setFont(content, FONT_TENACITY);
                        } catch (Exception e) {
                            Log.e("TestUi4", "扩展面板字体应用失败: " + e.getMessage());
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
        dragText.setText("Movement ");
        dragText.setTextColor(COLOR_TEXT_WHITE);
        dragText.setTextSize(16);
        FontManager.setFont(dragText, FONT_TENACITY_BOLD);

        // 图标文字（a）
        TextView iconText = new TextView(activity);
        iconText.setText("f");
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
                    Log.e("TestUi4", "拖拽区域渐变加载失败: " + e.getMessage());
                }
            }
        });

        return dragContainer;
    }

    private void handleFunctionClick(String functionName, boolean isEnabled) {
        Log.d("Function", functionName + " " + (isEnabled ? "启用" : "禁用"));
        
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
     * 实现LanguageUpdateCallback接口的方法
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
        // 从同步管理器中注销
        uiSyncManager.unregisterUI(this);
        
        try {
            if (mainContainer.getParent() != null) {
                windowManager.removeView(mainContainer);
            }
        } catch (Exception e) {
            Log.e("SimpleUi", "销毁视图错误: " + e.getMessage(), e);
        }
    }
}