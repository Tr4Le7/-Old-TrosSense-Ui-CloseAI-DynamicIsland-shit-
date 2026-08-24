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
import android.view.View;
import android.view.ViewOutlineProvider;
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
import android.graphics.Rect;
import android.content.Context;
import android.graphics.BitmapFactory;
import android.widget.ImageView;
import android.view.animation.RotateAnimation;
import android.view.animation.Animation;
import android.os.Handler;
import android.os.Looper;

import com.example.xposedfloatingwindow.Menu.*;
import com.google.android.material.shape.MaterialShapeDrawable;
import com.google.android.material.shape.CornerFamily;
import com.google.android.material.shape.ShapeAppearanceModel;

import java.util.HashMap;
import java.util.Map;

public class TestUi implements LanguageChg.LanguageUpdateCallback, UISyncManager.UIInterface {
    // 尺寸常量（保持不变）
    private static final float UI_SCALE = 0.8f;
    private static final int UI_WIDTH = 500;
    private static final int DRAG_AREA_HEIGHT = 90;
    private static final int MAIN_CONTAINER_HEIGHT = 1190;
    private static final int CORNER_RADIUS = 25;
    private static final int FUNCTION1_EXPAND_PANEL_HEIGHT = 500;
    private static final int EXPAND_PANEL_HEIGHT = 100;
    private static final int ANIM_DURATION = 300;
    private static final int CLICK_THRESHOLD_DP = 10;
    private static final int ACTION_DELAY_MS = 300;
    private static final int MAX_CLICK_DURATION = 200;
    private static final int FUNCTION_ITEM_HEIGHT = 80;
    private static final int SWITCH_WIDTH = 450;
    private static final int EXPAND_WIDTH = 50;
    private static final int SLIDER_CONTAINER_HEIGHT = 60;
    private static final int SIZE_SLIDER_MOVE_THRESHOLD = 3;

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

    // 字体
    private static final String FONT_TENACITY_BOLD = "fonts/tenacity-bold.ttf";
    private static final String FONT_TENACITY = "fonts/tenacity.ttf";
    private static final String FONT_ICON = "fonts/icon.ttf";

    private final Activity activity;
    private final FrameLayout mainContainer;
    private final FrameLayout decorView;
    private boolean isShowing = false;
    private boolean isCollapsed = false;
    private int lastX, lastY;
    private boolean isDragging = false;
    private float startX, startY;
    private final float clickThresholdPx;
    private long lastActionTime = 0;
    private WindowManager windowManager;
    private WindowManager.LayoutParams layoutParams;
    private long lastTouchDownTime = 0;
    private FrameLayout dragArea;
    private ScrollView contentScrollView;
    private ValueAnimator currentAnim;
    private boolean isClickEnabled = true;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final long CLICK_DEBOUNCE_DELAY = 300;
    private boolean isFunctionsListShown = false;
    private Keybind2 keybind2;
    private Bitmap originalArrowBitmap;
    private Bitmap whiteArrowBitmap;
    private WindowAnimationManager animationManager;
    private LanguageChg languageChg;
    private LinearLayout contentArea;
    private Uitest uitest;

    // HudEditor 相关成员变量
    private LinearLayout hudEditorItem;
    private LinearLayout hudEditorExpandPanel;
    private HudEditor hudEditor;

    private final HashMap<String, Boolean> functionStates = new HashMap<>();
    private Function1 function1;

    private static final String[] FUNCTION_NAMES = {
            "HudEditor", "Animations", "2DESP", "HitParticles", "ItemPhysics",
            "DvdWaterMark", "JumpCircle", "ArrayList", "Notification", "Particles",
            "RangeESP", "TargetESP", "TargetHUD", "Trail"
    };

    // 功能模块映射
    private final Map<String, FunctionModule> functionModules = new HashMap<>();

    static { System.loadLibrary("libajarAI"); }
    public native void startnative10();
    public native void nativestart1();
    public native void startdraw2();
    public native void starthook2();
    public native void printAllUniformNames();
    public native void startabc2();
    public native void testadd();
    public native void starthook();

    private int dpToPx(int dp) {
        DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
        return (int) (dp * metrics.density * UI_SCALE);
    }

    public TestUi(Activity activity) {
        this.activity = activity;
        this.windowManager = (WindowManager) activity.getSystemService(Context.WINDOW_SERVICE);
        this.decorView = (FrameLayout) activity.getWindow().getDecorView();
        this.mainContainer = createMainContainer();
        this.clickThresholdPx = CLICK_THRESHOLD_DP * activity.getResources().getDisplayMetrics().density;
        this.function1 = Function1.getInstance(activity);
        this.animationManager = new WindowAnimationManager(activity);
        this.languageChg = LanguageChg.getInstance();
        LanguageChg.registerUI(this);
        UISyncManager.getInstance().registerUI(this);

        // 注册功能模块
        registerModules();

        functionStates.put("ArrayList", false);
        functionStates.put("Notification", true);

        activity.runOnUiThread(this::initView);
        setupDragListener();
    }

    private void registerModules() {
        functionModules.put("DvdWaterMark", new DvdWaterMark(activity));
        // 后续其他功能可继续添加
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
        int x = (int) (screenWidth * 0.65);
        int y = dpToPx(54);

        layoutParams = new WindowManager.LayoutParams(
                totalWidth, totalHeight,
                WindowManager.LayoutParams.TYPE_BASE_APPLICATION,
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH |
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN |
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        layoutParams.gravity = Gravity.TOP | Gravity.START;
        layoutParams.x = x;
        layoutParams.y = y;
    }

    public ViewGroup getContentArea() {
        if (contentScrollView != null && contentScrollView.getChildCount() > 0) {
            View child = contentScrollView.getChildAt(0);
            if (child instanceof ViewGroup) {
                return (ViewGroup) child;
            }
        }
        return null;
    }

    public void animateFunctionBar(boolean isEnabled) {
        LinearLayout contentArea = (LinearLayout) contentScrollView.getChildAt(0);
        for (int i = 0; i < contentArea.getChildCount(); i++) {
            View item = contentArea.getChildAt(i);
            if (item instanceof LinearLayout) {
                LinearLayout itemRow = (LinearLayout) ((LinearLayout) item).getChildAt(0);
                TextView functionTextView = itemRow.findViewWithTag("abc");
                ImageView arrowIcon = itemRow.findViewWithTag("arrow_icon");

                if (functionTextView != null && arrowIcon != null) {
                    String functionName = functionTextView.getText().toString();
                    boolean isActive = "DvdWaterMark".equals(functionName) && isEnabled;

                    ValueAnimator textColorAnim = ValueAnimator.ofArgb(
                            functionTextView.getCurrentTextColor(),
                            isActive ? COLOR_DRAG_AREA : 0xFFB7B7B7);
                    textColorAnim.setDuration(300);
                    textColorAnim.addUpdateListener(
                            animation -> functionTextView.setTextColor((int) animation.getAnimatedValue()));

                    ValueAnimator arrowColorAnim = ValueAnimator.ofArgb(
                            arrowIcon.getColorFilter() == null ? Color.TRANSPARENT : COLOR_TEXT_WHITE,
                            isActive ? COLOR_DRAG_AREA : Color.TRANSPARENT);
                    arrowColorAnim.setDuration(300);
                    arrowColorAnim.addUpdateListener(
                            animation -> arrowIcon.setColorFilter((int) animation.getAnimatedValue()));

                    textColorAnim.start();
                    arrowColorAnim.start();
                }
            }
        }
    }

    private FrameLayout createMainContainer() {
        FrameLayout container = new FrameLayout(activity);
        container.setClipToOutline(true);
        container.setZ(1f);
        container.setLayerType(View.LAYER_TYPE_SOFTWARE, null);

        int borderWidthPx = dpToPx(BORDER_WIDTH) / 3;
        int cornerRadiusPx = dpToPx(CORNER_RADIUS) / 3;

        container.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), cornerRadiusPx);
            }
        });

        container.setBackgroundColor(COLOR_BORDER);

        FrameLayout innerContainer = new FrameLayout(activity);
        int innerCornerRadius = cornerRadiusPx;
        innerContainer.setClipToOutline(true);
        innerContainer.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), innerCornerRadius);
            }
        });

        innerContainer.setBackgroundColor(COLOR_BG_DARK);

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        params.setMargins(borderWidthPx, borderWidthPx, borderWidthPx, borderWidthPx);
        innerContainer.setLayoutParams(params);

        container.addView(innerContainer);
        container.setVisibility(View.GONE);

        container.post(new Runnable() {
            @Override
            public void run() {
                try {
                    if (container.getWidth() > 0 && container.getHeight() > 0) {
                        UiColorModule.applyBorderGradient(mainContainer);
                    } else {
                        container.post(this);
                    }
                } catch (Exception e) {
                    Log.e("TestUi", "边框渐变加载失败: " + e.getMessage());
                }
            }
        });

        return container;
    }

    private void collapse() {
        int borderWidthPx = dpToPx(BORDER_WIDTH) / 3;
        int dragAreaHeightPx = dpToPx(DRAG_AREA_HEIGHT) / 3;
        int collapsedHeight = dragAreaHeightPx + (borderWidthPx * 2);
        collapsedHeight = Math.max(collapsedHeight, dragAreaHeightPx + borderWidthPx * 2);

        ValueAnimator animator = ValueAnimator.ofInt(layoutParams.height, collapsedHeight);
        animator.addUpdateListener(animation -> {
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
        animator.addUpdateListener(animation -> {
            layoutParams.height = (int) animation.getAnimatedValue();
            windowManager.updateViewLayout(mainContainer, layoutParams);
        });
        animator.setDuration(ANIM_DURATION).start();
        isCollapsed = false;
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

            dragArea = createDragAreaWithGradient();
            contentLayout.addView(dragArea);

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

            // 监听功能状态变化，用于更新 UI 背景
            FunctionState.registerListener(new FunctionState.FunctionStateListener() {
                @Override
                public void onFunctionStateChanged(String functionName, boolean enabled) {
                    if (FunctionState.FUNCTION_DVD_WATERMARK.equals(functionName)) {
                        activity.runOnUiThread(() -> {
                            functionStates.put(functionName, enabled);
                            updateFunctionItemBackground(functionName, enabled);
                        });
                    }
                }
            });

        } catch (Exception e) {
            Log.e("TestUi", "初始化视图错误: " + e.getMessage(), e);
            try {
                if (mainContainer.getParent() != null) {
                    windowManager.removeView(mainContainer);
                }
            } catch (Exception ex) {
                Log.e("TestUi", "移除视图错误: " + ex.getMessage(), ex);
            }
        }
    }

    private void updateFunctionItemBackground(String functionName, boolean enabled) {
        LinearLayout contentArea = (LinearLayout) contentScrollView.getChildAt(0);
        for (int i = 0; i < contentArea.getChildCount(); i++) {
            View item = contentArea.getChildAt(i);
            if (item instanceof LinearLayout) {
                FrameLayout itemContainer = (FrameLayout) ((LinearLayout) item).getChildAt(0);
                LinearLayout itemRow = (LinearLayout) itemContainer.getChildAt(1);
                TextView textView = itemRow.findViewWithTag(functionName);
                if (textView != null && functionName.equals(textView.getText().toString())) {
                    animateFunctionItemBackground(itemContainer, functionName);
                    break;
                }
            }
        }
    }

    private FrameLayout createDragAreaWithGradient() {
        int dragAreaHeightPx = dpToPx(DRAG_AREA_HEIGHT) / 3;

        FrameLayout dragContainer = new FrameLayout(activity);
        dragContainer.setLayoutParams(
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dragAreaHeightPx));

        UiColorModule.TextureGradientView gradientView = new UiColorModule.TextureGradientView(
                activity, UiColorModule.TYPE_DRAG_AREA);
        gradientView.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        gradientView.setTag("drag_gradient");
        gradientView.setClickable(false);
        gradientView.setFocusable(false);
        gradientView.setFocusableInTouchMode(false);
        gradientView.setOnTouchListener((v, event) -> false);

        LinearLayout dragContent = new LinearLayout(activity);
        dragContent.setOrientation(LinearLayout.HORIZONTAL);
        dragContent.setGravity(Gravity.CENTER);
        dragContent.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        dragContent.setBackgroundColor(COLOR_DRAG_AREA);

        LinearLayout dragTextLayout = new LinearLayout(activity);
        dragTextLayout.setOrientation(LinearLayout.HORIZONTAL);
        dragTextLayout.setGravity(Gravity.CENTER);

        TextView dragText = new TextView(activity);
        dragText.setText("Render ");
        dragText.setTextColor(COLOR_TEXT_WHITE);
        dragText.setTextSize(16);
        FontManager.setFont(dragText, FONT_TENACITY_BOLD);

        TextView iconText = new TextView(activity);
        iconText.setText("d");
        iconText.setTextColor(COLOR_TEXT_WHITE);
        iconText.setTextSize(16);
        FontManager.setFont(iconText, FONT_ICON);

        dragTextLayout.addView(dragText);
        dragTextLayout.addView(iconText);
        dragContent.addView(dragTextLayout);

        dragContainer.addView(gradientView);
        dragContainer.addView(dragContent);

        dragContainer.post(new Runnable() {
            @Override
            public void run() {
                try {
                    if (gradientView.getWidth() > 0 && gradientView.getHeight() > 0) {
                        dragContent.setBackgroundColor(Color.TRANSPARENT);
                    } else {
                        dragContainer.post(this);
                    }
                } catch (Exception e) {
                    Log.e("TestUi", "拖拽区域渐变加载失败: " + e.getMessage());
                }
            }
        });

        return dragContainer;
    }

    private LinearLayout createFunctionItem(String functionName) {
        int functionItemHeightPx = dpToPx(FUNCTION_ITEM_HEIGHT) / 3;
        int switchWidthPx = dpToPx(SWITCH_WIDTH) / 3;
        int expandWidthPx = dpToPx(EXPAND_WIDTH) / 3;

        FrameLayout itemContainer = new FrameLayout(activity);
        itemContainer.setLayoutParams(
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, functionItemHeightPx));

        UiColorModule.TextureGradientView gradientView = new UiColorModule.TextureGradientView(
                activity, UiColorModule.TYPE_FUNCTION_ITEM);
        gradientView.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        gradientView.setVisibility(View.GONE);
        gradientView.setAlpha(0f);
        gradientView.setTag("precreated_gradient");
        gradientView.setClickable(false);
        gradientView.setFocusable(false);
        gradientView.setFocusableInTouchMode(false);
        gradientView.setOnTouchListener((v, event) -> false);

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
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        String displayText = languageChg.getFunctionText(functionName);
        itemText.setText(displayText);
        itemText.setTag(functionName);
        itemText.setTextColor(0xFFB7B7B7);
        itemText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        itemText.setGravity(Gravity.CENTER_VERTICAL);
        int textPaddingPx = dpToPx(20) / 3;
        itemText.setPadding(textPaddingPx, 0, 0, dpToPx(10) / 3);
        switchArea.addView(itemText);
        itemRow.addView(switchArea);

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
        LinearLayout.LayoutParams arrowParams =
                new LinearLayout.LayoutParams(arrowSizePx, arrowSizePx);
        arrowIcon.setLayoutParams(arrowParams);
        arrowIcon.setTag("arrow_icon");
        expandArea.addView(arrowIcon);
        itemRow.addView(expandArea);

        itemContainer.addView(gradientView);
        itemContainer.addView(itemRow);

        FontManager.setFont(itemText, FONT_TENACITY);

        LinearLayout expandPanel = new LinearLayout(activity);
        expandPanel.setLayoutParams(
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0));
        expandPanel.setBackgroundColor(COLOR_EXPAND_BG);
        expandPanel.setVisibility(View.GONE);
        expandPanel.setOrientation(LinearLayout.VERTICAL);
        int panelPaddingPx = dpToPx(20) / 3;
        expandPanel.setPadding(panelPaddingPx, dpToPx(10) / 3, panelPaddingPx, dpToPx(30) / 3);

        // 通用快捷键开关（除特殊功能外）
        if (!"ArrayList".equals(functionName) && !"HudEditor".equals(functionName) && !"DvdWaterMark".equals(functionName)) {
            FunctionKeybind.addFunctionKeybind(activity, expandPanel, functionName);
        }

        LinearLayout finalContainer = new LinearLayout(activity);
        finalContainer.setOrientation(LinearLayout.VERTICAL);
        finalContainer.setLayoutParams(
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, functionItemHeightPx));

        finalContainer.addView(itemContainer);
        finalContainer.addView(expandPanel);

        // 特殊功能扩展面板
        if ("ArrayList".equals(functionName)) {
            keybind2 = new Keybind2(activity);
            keybind2.setTestUi(this);
            expandPanel.addView(keybind2);
       } else if ("HudEditor".equals(functionName)) {
    // 保存 HudEditor 相关视图引用
    hudEditorItem = finalContainer;
    hudEditorExpandPanel = expandPanel;
    
    // 创建 HudEditor 实例（它会向 expandPanel 添加颜色选择器行和容器）
    hudEditor = new HudEditor(activity, expandPanel);
    
    // 设置高度变化监听
    hudEditor.setOnHeightChangeListener(() -> {
        activity.runOnUiThread(() -> {
            if (hudEditorItem == null || hudEditorExpandPanel == null) return;
            if (hudEditorExpandPanel.getVisibility() != View.VISIBLE) return;
            
            hudEditorExpandPanel.post(() -> {
                int newPanelHeight = calculateHudEditorHeight(hudEditorExpandPanel);
                animateHudEditorHeight(hudEditorItem, hudEditorExpandPanel, newPanelHeight);
            });
        });
    });
    
    // 手动创建快捷键开关，并插入到 expandPanel 的第一个位置（索引 0）
    FunctionKeybind keybindSwitch = new FunctionKeybind(activity, "HudEditor");
    expandPanel.addView(keybindSwitch, 0);  // 确保快捷键开关显示在最上方
        } else {
            // 其他功能使用模块化扩展面板
            FunctionModule module = functionModules.get(functionName);
            if (module != null) {
                module.createExpandPanel(activity, expandPanel);
            }
        }

        return finalContainer;
    }
    
private int calculateHudEditorHeight(LinearLayout expandPanel) {
    int totalHeight = 0;
    int parentWidth = expandPanel.getWidth(); // 获取当前父容器宽度
    if (parentWidth <= 0) {
        // 若宽度无效，强制测量一次（通常不会发生，因为此方法在 post 中调用）
        parentWidth = dpToPx(UI_WIDTH) / 3; // 使用预设宽度作为后备
    }
    for (int i = 0; i < expandPanel.getChildCount(); i++) {
        View child = expandPanel.getChildAt(i);
        if (child.getVisibility() == View.VISIBLE) {
            // 使用父容器宽度作为最大宽度测量
            child.measure(
                View.MeasureSpec.makeMeasureSpec(parentWidth, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            );
            totalHeight += child.getMeasuredHeight();

            // 加上外边距
            ViewGroup.LayoutParams params = child.getLayoutParams();
            if (params instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams marginParams = (ViewGroup.MarginLayoutParams) params;
                totalHeight += marginParams.topMargin + marginParams.bottomMargin;
            }
        }
    }
    totalHeight += dpToPx(15); // 额外的内边距补偿
    return totalHeight;
}

    /**
     * 为 HudEditor 执行高度变化动画
     */
    private void animateHudEditorHeight(LinearLayout item, LinearLayout expandPanel, int newPanelHeight) {
        int fixedHeight = dpToPx(FUNCTION_ITEM_HEIGHT) / 3;          // 固定行高
        int newTotalHeight = fixedHeight + newPanelHeight;           // 新的总高度
        int currentTotalHeight = item.getLayoutParams().height;      // 当前总高度
        
        if (currentTotalHeight == newTotalHeight) return;
        
        // 取消可能正在进行的动画
        if (currentAnim != null) currentAnim.cancel();
        
        currentAnim = ValueAnimator.ofInt(currentTotalHeight, newTotalHeight);
        currentAnim.setDuration(ANIM_DURATION);
        currentAnim.addUpdateListener(animation -> {
            int val = (int) animation.getAnimatedValue();
            // 更新 item 的总高度
            ViewGroup.LayoutParams itemParams = item.getLayoutParams();
            itemParams.height = val;
            item.setLayoutParams(itemParams);
            
            // 更新 expandPanel 的高度
            int panelHeight = val - fixedHeight;
            if (panelHeight < 0) panelHeight = 0;
            ViewGroup.LayoutParams panelParams = expandPanel.getLayoutParams();
            panelParams.height = panelHeight;
            expandPanel.setLayoutParams(panelParams);
        });
        currentAnim.start();
    }

    private void setupFunctionItemClick(final LinearLayout item, final String functionName) {
        FrameLayout itemContainer = (FrameLayout) item.getChildAt(0);
        LinearLayout itemRow = (LinearLayout) itemContainer.getChildAt(1);
        View switchArea = itemRow.getChildAt(0);
        View expandArea = itemRow.getChildAt(1);

        switchArea.setOnClickListener(v -> {
            boolean currentState = functionStates.get(functionName);
            functionStates.put(functionName, !currentState);
            animateFunctionItemBackground(itemContainer, functionName);

            // 通知功能模块状态变化
            FunctionModule module = functionModules.get(functionName);
            if (module != null) {
                module.onStateChanged(!currentState);
            }

            handleFunctionClick(functionName, !currentState);
        });

        expandArea.setOnClickListener(v -> {
            if (!isClickEnabled) return;
            isClickEnabled = false;
            toggleExpandPanel(item, functionName);
            handler.postDelayed(() -> isClickEnabled = true, CLICK_DEBOUNCE_DELAY);
        });
    }

    public void animateFunctionItemBackground(final FrameLayout itemContainer, String functionName) {
        boolean currentState = functionStates.get(functionName);

        LinearLayout itemRow = (LinearLayout) itemContainer.getChildAt(1);
        final TextView functionTextView = (TextView) itemRow.findViewWithTag(functionName);
        ImageView arrowIcon = itemRow.findViewWithTag("arrow_icon");

        if (functionTextView == null) {
            TextView tempTextView = itemRow.findViewWithTag("abc");
            if (tempTextView != null) {
                handleOldTextViewAnimation(tempTextView, currentState);
                return;
            }
        }

        if (functionTextView == null) return;

        int currentTextColor = functionTextView.getCurrentTextColor();
        int targetTextColor = currentState ? Color.WHITE : 0xFFB7B7B7;

        ValueAnimator textColorAnim = ValueAnimator.ofArgb(currentTextColor, targetTextColor);
        textColorAnim.setDuration(ANIM_DURATION);
        textColorAnim.addUpdateListener(
                animation -> functionTextView.setTextColor((int) animation.getAnimatedValue()));

        UiColorModule.TextureGradientView gradientView = itemContainer.findViewWithTag("precreated_gradient");
        if (gradientView != null) {
            if (currentState) {
                gradientView.setVisibility(View.VISIBLE);
                gradientView.setAlpha(0f);
                gradientView.animate()
                        .alpha(1f)
                        .setDuration(250)
                        .start();
                itemRow.setBackgroundColor(Color.TRANSPARENT);
            } else {
                gradientView.animate()
                        .alpha(0f)
                        .setDuration(250)
                        .withEndAction(() -> {
                            gradientView.setVisibility(View.GONE);
                            itemRow.setBackgroundColor(COLOR_BG_DARK);
                        })
                        .start();
            }
        }

        textColorAnim.start();

        if (arrowIcon != null) {
            if (currentState && whiteArrowBitmap != null) {
                arrowIcon.setImageBitmap(whiteArrowBitmap);
            } else if (!currentState && originalArrowBitmap != null) {
                arrowIcon.setImageBitmap(originalArrowBitmap);
            }
        }
    }

    private void handleOldTextViewAnimation(final TextView textView, boolean currentState) {
        int currentTextColor = textView.getCurrentTextColor();
        int targetTextColor = currentState ? Color.WHITE : 0xFFB7B7B7;

        ValueAnimator textColorAnim = ValueAnimator.ofArgb(currentTextColor, targetTextColor);
        textColorAnim.setDuration(ANIM_DURATION);
        textColorAnim.addUpdateListener(
                animation -> textView.setTextColor((int) animation.getAnimatedValue()));
        textColorAnim.start();
    }

    private void toggleExpandPanel(final LinearLayout item, final String functionName) {
        final LinearLayout expandPanel = (LinearLayout) item.getChildAt(1);
        if (expandPanel == null) {
            Log.e("TestUi", "扩展面板为空");
            return;
        }

        FrameLayout itemContainer = (FrameLayout) item.getChildAt(0);
        LinearLayout itemRow = (LinearLayout) itemContainer.getChildAt(1);
        ImageView arrowIcon = itemRow.findViewWithTag("arrow_icon");

        TextView functionTextView = null;
        for (int i = 0; i < itemRow.getChildCount(); i++) {
            View child = itemRow.getChildAt(i);
            if (child instanceof LinearLayout) {
                LinearLayout childLayout = (LinearLayout) child;
                for (int j = 0; j < childLayout.getChildCount(); j++) {
                    View innerChild = childLayout.getChildAt(j);
                    if (innerChild instanceof TextView) {
                        TextView textView = (TextView) innerChild;
                        if (functionName.equals(textView.getTag()) ||
                                "abc".equals(textView.getTag()) ||
                                functionName.equals(textView.getText().toString())) {
                            functionTextView = textView;
                            break;
                        }
                    }
                }
            }
        }

        if (arrowIcon == null) {
            Log.e("TestUi", "箭头图标为空");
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

        int targetHeight;
        if (isExpanded) {
            targetHeight = 0;
        } else {
            if ("HudEditor".equals(functionName)) {
                expandPanel.post(() -> {
                    int measuredHeight = calculateHudEditorHeight(expandPanel);
                    startExpandAnimation(item, expandPanel, arrowIcon, isFunctionEnabled, measuredHeight);
                });
                return;
            } else {
                expandPanel.measure(
                        View.MeasureSpec.makeMeasureSpec(expandPanel.getWidth(), View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                );
                int contentHeight = expandPanel.getMeasuredHeight();
                int extraPadding = dpToPx(3) / 3;
                targetHeight = contentHeight + extraPadding;

                int maxHeight = dpToPx(800) / 3;
                if (targetHeight > maxHeight) {
                    targetHeight = maxHeight;
                }
            }
        }

        startExpandAnimation(item, expandPanel, arrowIcon, isFunctionEnabled, targetHeight);
    }


    private void startExpandAnimation(final LinearLayout item, final LinearLayout expandPanel,
                                      final ImageView arrowIcon, final boolean isFunctionEnabled,
                                      final int targetHeight) {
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

        ValueAnimator heightAnim = ValueAnimator.ofInt(
                isExpanded ? expandPanel.getHeight() : 0,
                isExpanded ? 0 : targetHeight
        );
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
                expandPanel.requestLayout();
            }
        });

        heightAnim.start();
    }

    private void handleFunctionClick(String functionName, boolean isEnabled) {
        Log.d("Function", functionName + " " + (isEnabled ? "启用" : "禁用"));

        switch (functionName) {
            case "HudEditor":
                if (isEnabled) {
                    uitest.show();
                    DynamicIsland.showWatermarkAnimation(true, "HudEditor");
                } else {
                    DynamicIsland.showWatermarkAnimation(false, "HudEditor");
                }
                break;
            case "Animations":
                if (isEnabled) {
                    starthook2();
                    System.loadLibrary("libajarAI");
                    DynamicIsland.showWatermarkAnimation(true, "Animations");
                } else {
                    DynamicIsland.showWatermarkAnimation(false, "Animations");
                }
                break;
            case "2DESP":
                if (isEnabled) {
                    OpenGLDrawer.start();
                    System.loadLibrary("libajarAI");
                    DynamicIsland.showWatermarkAnimation(true, "2DESP");
                } else {
                    DynamicIsland.showWatermarkAnimation(false, "2DESP");
                }
                break;
            case "HitParticles":
                if (isEnabled) {
                    System.loadLibrary("libajarAI");
                    DynamicIsland.showWatermarkAnimation(true, "HitParticles");
                } else {
                    DynamicIsland.showWatermarkAnimation(false, "HitParticles");
                }
                break;
            case "ItemPhysics":
                if (isEnabled) {
                    System.loadLibrary("libajarAI");
                    DynamicIsland.showWatermarkAnimation(true, "ItemPhysics");
                } else {
                    DynamicIsland.showWatermarkAnimation(false, "ItemPhysics");
                }
                break;
            case "DvdWaterMark":
                // 已由模块处理，此处不再执行任何操作
                break;
            case "JumpCircle":
                if (isEnabled) {
                    System.loadLibrary("libajarAI");
                    DynamicIsland.showWatermarkAnimation(true, "JumpCircle");
                } else {
                    DynamicIsland.showWatermarkAnimation(false, "JumpCircle");
                }
                break;
            case "ArrayList":
                isFunctionsListShown = isEnabled;
                Function2.toggle(isEnabled, activity, functionStates);
                DynamicIsland.showWatermarkAnimation(isEnabled, "ArrayList");
                if (keybind2 != null) {
                    keybind2.setButtonActive(isEnabled);
                }
                break;
            case "Notification":
                if (isEnabled) {
                    System.loadLibrary("libajarAI");
                    DynamicIsland.showWatermarkAnimation(true, "Notification");
                } else {
                    DynamicIsland.showWatermarkAnimation(false, "Notification");
                }
                break;
            case "Particles":
                if (isEnabled) {
                    System.loadLibrary("libajarAI");
                    DynamicIsland.showWatermarkAnimation(true, "Particles");
                } else {
                    DynamicIsland.showWatermarkAnimation(false, "Particles");
                }
                break;
            case "RangeESP":
                if (isEnabled) {
                    System.loadLibrary("libajarAI");
                    DynamicIsland.showWatermarkAnimation(true, "RangeESP");
                } else {
                    DynamicIsland.showWatermarkAnimation(false, "RangeESP");
                }
                break;
            case "TargetESP":
                if (isEnabled) {
                    System.loadLibrary("libajarAI");
                    DynamicIsland.showWatermarkAnimation(true, "TargetESP");
                } else {
                    DynamicIsland.showWatermarkAnimation(false, "TargetESP");
                }
                break;
            case "TargetHUD":
                if (isEnabled) {
                    System.loadLibrary("libajarAI");
                    StartAnimationMenu.startAnimation();
                    DynamicIsland.showWatermarkAnimation(true, "TargetHUD");
                } else {
                    DynamicIsland.showWatermarkAnimation(false, "TargetHUD");
                }
                break;
            case "Trail":
                if (isEnabled) {
                    System.loadLibrary("libajarAI");
                    StartAnimationMenu.startAnimation();
                    DynamicIsland.showWatermarkAnimation(true, "Trail");
                } else {
                    DynamicIsland.showWatermarkAnimation(false, "Trail");
                }
                break;
            default:
                break;
        }

        if (isFunctionsListShown) {
            Function2.updateFunctionsList(activity, functionStates);
        }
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
                        layoutParams.x = initialX + (int) (event.getRawX() - initialTouchX);
                        layoutParams.y = initialY + (int) (event.getRawY() - initialTouchY);
                        windowManager.updateViewLayout(mainContainer, layoutParams);
                        return true;

                    case MotionEvent.ACTION_UP:
                        if (SystemClock.uptimeMillis() - lastActionTime >= ACTION_DELAY_MS
                                && Math.abs(event.getRawX() - initialTouchX) < clickThresholdPx
                                && Math.abs(event.getRawY() - initialTouchY) < clickThresholdPx) {
                            toggleCollapse();
                            lastActionTime = SystemClock.uptimeMillis();
                        }
                        return true;
                }
                return false;
            }
        });
    }

    public void toggleVisibility() {
        long now = SystemClock.uptimeMillis();
        if (now - lastActionTime >= ACTION_DELAY_MS) {
            activity.runOnUiThread(() -> {
                if (isShowing) {
                    startDismissAnimation();
                } else {
                    startShowAnimation();
                }
            });
            lastActionTime = now;
        }
    }

    private void startShowAnimation() {
        animationManager.showFromCenter(
                mainContainer,
                layoutParams,
                animationResult -> isShowing = true);
    }

    private void startDismissAnimation() {
        animationManager.hideToCenter(
                mainContainer,
                layoutParams,
                animationResult -> {
                    isShowing = false;
                    try {
                        if (mainContainer.getParent() != null) {
                            windowManager.removeView(mainContainer);
                        }
                    } catch (Exception e) {
                        Log.e("TestUi", "移除视图错误: " + e.getMessage(), e);
                    }
                });
    }

    @Override
    public void show() {
        if (activity == null || isShowing) return;

        activity.runOnUiThread(() -> {
            if (mainContainer.getParent() == null) {
                if (layoutParams == null) createLayoutParams();
                try {
                    windowManager.addView(mainContainer, layoutParams);
                } catch (Exception e) {
                    return;
                }
            }
            mainContainer.setVisibility(View.VISIBLE);
            animationManager.showFromCenter(mainContainer, layoutParams, animationResult -> isShowing = true);
        });
    }

    @Override
    public void hide() {
        if (activity == null || !isShowing) return;

        activity.runOnUiThread(() -> {
            animationManager.hideToCenter(mainContainer, layoutParams, animationResult -> {
                isShowing = false;
                mainContainer.setVisibility(View.GONE);
            });
        });
    }

    @Override
    public boolean isShowing() {
        return isShowing;
    }

    private void toggleCollapse() {
        if (isCollapsed) expand();
        else collapse();
    }

    public FrameLayout getMainContainer() {
        return mainContainer;
    }

    @Override
    public void updateAllFunctionTexts() {
        activity.runOnUiThread(() -> {
            if (contentArea == null) return;
            for (int i = 0; i < contentArea.getChildCount(); i++) {
                View child = contentArea.getChildAt(i);
                if (child instanceof LinearLayout) {
                    LinearLayout item = (LinearLayout) child;
                    FrameLayout itemContainer = (FrameLayout) item.getChildAt(0);
                    if (itemContainer != null) {
                        LinearLayout itemRow = (LinearLayout) itemContainer.getChildAt(1);
                        if (itemRow != null) {
                            for (String functionName : FUNCTION_NAMES) {
                                TextView textView = (TextView) itemRow.findViewWithTag(functionName);
                                if (textView != null) {
                                    String newText = languageChg.getFunctionText(functionName);
                                    textView.setText(newText);
                                    break;
                                }
                            }
                        }
                    }
                }
            }
        });
    }

    public void destroy() {
        LanguageChg.unregisterUI(this);
        UISyncManager.getInstance().unregisterUI(this);
        
        // 清理 HudEditor 资源
        if (hudEditor != null) {
            hudEditor.cleanup();
            hudEditor = null;
        }
        
        try {
            if (mainContainer.getParent() != null) {
                windowManager.removeView(mainContainer);
            }
        } catch (Exception e) {
            Log.e("TestUi", "销毁视图错误: " + e.getMessage(), e);
        }
        
        hudEditorItem = null;
        hudEditorExpandPanel = null;
    }
}