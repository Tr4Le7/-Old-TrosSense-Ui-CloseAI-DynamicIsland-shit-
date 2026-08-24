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
import android.content.Context;
import android.widget.ImageView;
import android.view.animation.RotateAnimation;
import android.view.animation.Animation;
import android.os.Handler;
import android.os.Looper;
import java.util.HashMap;
import java.io.Serializable;

public class TestUi6 implements LanguageChg.LanguageUpdateCallback, UISyncManager.UIInterface {
    // 尺寸常量（DP）
    private static final int UI_WIDTH_DP = 500;
    private static final int DRAG_AREA_HEIGHT_DP = 90;
    private static final int MAIN_CONTAINER_HEIGHT_DP = 800;
    private static final int CORNER_RADIUS_DP = 25;
    private static final int EXPAND_PANEL_HEIGHT_DP = 100;
    private static final int FUNCTION_ITEM_HEIGHT_DP = 80;
    private static final int SWITCH_WIDTH_DP = 450;
    private static final int EXPAND_WIDTH_DP = 50;
    private static final int BORDER_WIDTH_DP = 10;
    private static final int CLICK_THRESHOLD_DP = 10;
    
    // 文字大小（SP，但会转为像素）
    private static final int DRAG_TEXT_SIZE_SP = 16;
    private static final int FUNCTION_TEXT_SIZE_SP = 13;
    private static final int EXPAND_PANEL_TEXT_SIZE_SP = 12;
    private static final int ICON_TEXT_SIZE_SP = 16;

    // 动画常量
    private static final int ANIM_DURATION = 300;
    private static final int ACTION_DELAY_MS = 300;
    private static final long CLICK_DEBOUNCE_DELAY = 300;
    
    // 颜色常量
    private static final int COLOR_BG_DARK = 0xFF222222;
    private static final int COLOR_DRAG_AREA = 0xFFF2BCA7;
    private static final int COLOR_TEXT_WHITE = Color.rgb(245, 245, 245);
    private static final int COLOR_BORDER = 0xFFF2BCA7;
    private static final int COLOR_EXPAND_BG = 0xFF1A1A1A;

    // 字体
    private static final String FONT_TENACITY_BOLD = "fonts/tenacity-bold.ttf";
    private static final String FONT_TENACITY = "fonts/tenacity.ttf";
    private static final String FONT_ICON = "fonts/icon.ttf";
    
    private final Activity activity;
    private final FrameLayout mainContainer;
    private boolean isShowing = false;
    private boolean isCollapsed = false;
    private float clickThresholdPx;
    private long lastActionTime = 0;
    private WindowManager windowManager;
    private WindowManager.LayoutParams layoutParams;
    private FrameLayout dragAreaContainer;
    private LinearLayout dragAreaContent;
    private ScrollView contentScrollView;
    private boolean isClickEnabled = true;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Bitmap originalArrowBitmap;
    private Bitmap whiteArrowBitmap;
    private WindowAnimationManager animationManager;
    private LinearLayout contentArea;
    private LanguageChg languageChg;
    private UISyncManager uiSyncManager;
    
    // 预计算的像素值
    private int borderWidthPx;
    private int uiWidthPx;
    private int dragAreaHeightPx;
    private int mainContainerHeightPx;
    private int cornerRadiusPx;
    private int expandPanelHeightPx;
    private int functionItemHeightPx;
    private int switchWidthPx;
    private int expandWidthPx;
    private float displayDensity;
    
    // 预计算的文字像素大小
    private int dragTextSizePx;
    private int functionTextSizePx;
    private int expandPanelTextSizePx;
    private int iconTextSizePx;
    
    // 状态
    private final HashMap<String, Boolean> expandStates = new HashMap<>();
    private final HashMap<String, Boolean> functionStates = new HashMap<>();
    private boolean isBorderGradientApplied = false;

    private static final String[] FUNCTION_NAMES = {
        "AutoClip", "ChestAura", "ChestStealer", "FastPlace", "Gapple", 
        "InvManager", "RemoteShop", "Scaffold", "Timer"
    };

    public static class SavedState implements Serializable {
        public boolean isCollapsed;
        public HashMap<String, Boolean> functionStates;
        public HashMap<String, Boolean> expandStates;
        public int windowX;
        public int windowY;
        
        public SavedState(boolean collapsed, HashMap<String, Boolean> functions, 
                         HashMap<String, Boolean> expands, int x, int y) {
            this.isCollapsed = collapsed;
            this.functionStates = new HashMap<>(functions);
            this.expandStates = new HashMap<>(expands);
            this.windowX = x;
            this.windowY = y;
        }
    }

    private void calculatePixelValues() {
        DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
        this.displayDensity = metrics.density;
        float scale = 0.8f; // 整体缩放
        
        // 布局尺寸保持不变
        this.borderWidthPx = (int) (BORDER_WIDTH_DP * displayDensity * scale / 3);
        this.uiWidthPx = (int) (UI_WIDTH_DP * displayDensity * scale / 3);
        this.dragAreaHeightPx = (int) (DRAG_AREA_HEIGHT_DP * displayDensity * scale / 3);
        this.mainContainerHeightPx = (int) (MAIN_CONTAINER_HEIGHT_DP * displayDensity * scale / 3);
        this.cornerRadiusPx = (int) (CORNER_RADIUS_DP * displayDensity * scale / 3);
        this.expandPanelHeightPx = (int) (EXPAND_PANEL_HEIGHT_DP * displayDensity * scale / 3);
        this.functionItemHeightPx = (int) (FUNCTION_ITEM_HEIGHT_DP * displayDensity * scale / 3);
        this.switchWidthPx = (int) (SWITCH_WIDTH_DP * displayDensity * scale / 3);
        this.expandWidthPx = (int) (EXPAND_WIDTH_DP * displayDensity * scale / 3);
        this.clickThresholdPx = CLICK_THRESHOLD_DP * displayDensity;
        
        // 文字大小 - 调整计算方式，使其和原来一样大
        // 原来使用 setTextSize(16) 相当于 16 * displayDensity
        // 我们不再除以3，保持和原来一样
        // 如果需要更大的文字，可以这样调整：
        this.dragTextSizePx = (int) (DRAG_TEXT_SIZE_SP * displayDensity); // 增加20%
        this.functionTextSizePx = (int) (FUNCTION_TEXT_SIZE_SP * displayDensity);
        this.expandPanelTextSizePx = (int) (EXPAND_PANEL_TEXT_SIZE_SP * displayDensity);
        this.iconTextSizePx = (int) (ICON_TEXT_SIZE_SP * displayDensity);
    }

    public TestUi6(Activity activity) {
        this.activity = activity;
        this.languageChg = LanguageChg.getInstance();
        this.uiSyncManager = UISyncManager.getInstance();
        
        calculatePixelValues();
        
        initFontManager();
        this.windowManager = (WindowManager) activity.getSystemService(Context.WINDOW_SERVICE);
        this.mainContainer = createMainContainer();
        this.animationManager = new WindowAnimationManager(activity);
        
        for (String name : FUNCTION_NAMES) {
            functionStates.put(name, false);
            expandStates.put(name, false);
        }
        
        LanguageChg.registerUI(this);
        uiSyncManager.registerUI(this);
        
        activity.runOnUiThread(this::initView);
        setupDragListener();
    }

    private void createLayoutParams() {
        DisplayMetrics metrics = new DisplayMetrics();
        windowManager.getDefaultDisplay().getMetrics(metrics);
        int screenWidth = metrics.widthPixels;

        int totalWidth = uiWidthPx + 2 * borderWidthPx;
        int totalHeight = mainContainerHeightPx + 2 * borderWidthPx;
        int x = (int) (screenWidth * 0.8);
        int y = (int) (54 * displayDensity * 0.8f / 3);

        layoutParams = new WindowManager.LayoutParams(
            totalWidth,
            totalHeight,
            WindowManager.LayoutParams.TYPE_APPLICATION,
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
        
        container.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), cornerRadiusPx);
            }
        });
        container.setBackgroundColor(COLOR_BORDER);

        FrameLayout innerContainer = new FrameLayout(activity);
        innerContainer.setClipToOutline(true);
        innerContainer.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), cornerRadiusPx);
            }
        });
        innerContainer.setBackgroundColor(COLOR_BG_DARK);

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 
            ViewGroup.LayoutParams.MATCH_PARENT);
        params.setMargins(borderWidthPx, borderWidthPx, borderWidthPx, borderWidthPx);
        innerContainer.setLayoutParams(params);

        container.addView(innerContainer);
        container.setVisibility(View.GONE);
        
        // 修复：使用新的Runnable而不是this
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
            // ignore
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
            Context moduleContext = activity.createPackageContext(
                "com.example.xposedfloatingwindow", Context.CONTEXT_IGNORE_SECURITY);
            FontManager.init(moduleContext);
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
            contentLayout.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT));

            // 拖拽区域
            dragAreaContainer = createDragAreaWithGradient();
            contentLayout.addView(dragAreaContainer);

            // 滚动区域
            contentScrollView = new ScrollView(activity);
            contentScrollView.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT));
            contentScrollView.setFillViewport(true);
            contentScrollView.setVerticalScrollBarEnabled(false);
            contentScrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);

            contentArea = new LinearLayout(activity);
            contentArea.setOrientation(LinearLayout.VERTICAL);
            contentArea.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

            // 功能项
            for (String name : FUNCTION_NAMES) {
                LinearLayout item = createFunctionItem(name);
                contentArea.addView(item);
            }

            contentScrollView.addView(contentArea);
            contentLayout.addView(contentScrollView);
            innerContainer.addView(contentLayout);

            windowManager.addView(mainContainer, layoutParams);
            mainContainer.setVisibility(View.GONE);

            // 确保渐变应用
            ensureBorderGradient();

        } catch (Exception e) {
            Log.e("SimpleUi", "初始化视图错误: " + e.getMessage(), e);
        }
    }

    private void ensureBorderGradient() {
        handler.post(new Runnable() {
            @Override
            public void run() {
                if (!isBorderGradientApplied && mainContainer.getWidth() > 0 && mainContainer.getHeight() > 0) {
                    try {
                        UiColorModule.applyBorderGradient(mainContainer);
                        isBorderGradientApplied = true;
                    } catch (Exception e) {
                        Log.e("TestUi2", "边框渐变加载失败: " + e.getMessage());
                    }
                } else if (!isBorderGradientApplied) {
                    handler.postDelayed(this, 50);
                }
            }
        });
    }

    private FrameLayout createDragAreaWithGradient() {
        FrameLayout dragContainer = new FrameLayout(activity);
        dragContainer.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dragAreaHeightPx));

        UiColorModule.TextureGradientView gradientView = new UiColorModule.TextureGradientView(
            activity, UiColorModule.TYPE_DRAG_AREA);
        gradientView.setLayoutParams(new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT));
        gradientView.setTag("drag_gradient");
        gradientView.setClickable(false);
        gradientView.setFocusable(false);

        dragAreaContent = new LinearLayout(activity);
        dragAreaContent.setOrientation(LinearLayout.HORIZONTAL);
        dragAreaContent.setGravity(Gravity.CENTER);
        dragAreaContent.setLayoutParams(new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT));
        dragAreaContent.setBackgroundColor(COLOR_DRAG_AREA);

        LinearLayout dragTextLayout = new LinearLayout(activity);
        dragTextLayout.setOrientation(LinearLayout.HORIZONTAL);
        dragTextLayout.setGravity(Gravity.CENTER);

        TextView dragText = new TextView(activity);
        dragText.setText("World ");
        dragText.setTextColor(COLOR_TEXT_WHITE);
        dragText.setTextSize(TypedValue.COMPLEX_UNIT_PX, dragTextSizePx);
        FontManager.setFont(dragText, FONT_TENACITY_BOLD);

        TextView iconText = new TextView(activity);
        iconText.setText("a");
        iconText.setTextColor(COLOR_TEXT_WHITE);
        iconText.setTextSize(TypedValue.COMPLEX_UNIT_PX, iconTextSizePx);
        FontManager.setFont(iconText, FONT_ICON);

        dragTextLayout.addView(dragText);
        dragTextLayout.addView(iconText);
        dragAreaContent.addView(dragTextLayout);

        dragContainer.addView(gradientView);
        dragContainer.addView(dragAreaContent);

        // 修复：使用新的Runnable
        dragContainer.post(new Runnable() {
            @Override
            public void run() {
                try {
                    if (gradientView.getWidth() > 0 && gradientView.getHeight() > 0) {
                        dragAreaContent.setBackgroundColor(Color.TRANSPARENT);
                    } else {
                        dragContainer.post(this);
                    }
                } catch (Exception e) {
                    Log.e("TestUi6", "拖拽区域渐变加载失败: " + e.getMessage());
                }
            }
        });

        return dragContainer;
    }

    private LinearLayout createFunctionItem(String functionName) {
        FrameLayout itemContainer = new FrameLayout(activity);
        itemContainer.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, functionItemHeightPx));

        UiColorModule.TextureGradientView gradientView = new UiColorModule.TextureGradientView(
            activity, UiColorModule.TYPE_FUNCTION_ITEM);
        gradientView.setLayoutParams(new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT));
        gradientView.setVisibility(View.GONE);
        gradientView.setAlpha(0f);
        gradientView.setTag("gradient_" + functionName);
        gradientView.setClickable(false);

        LinearLayout itemRow = new LinearLayout(activity);
        itemRow.setOrientation(LinearLayout.HORIZONTAL);
        itemRow.setLayoutParams(new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT));
        itemRow.setBackgroundColor(COLOR_BG_DARK);
        
        LinearLayout switchArea = new LinearLayout(activity);
        LinearLayout.LayoutParams switchParams = new LinearLayout.LayoutParams(
            switchWidthPx, ViewGroup.LayoutParams.MATCH_PARENT);
        switchArea.setLayoutParams(switchParams);
        switchArea.setBackgroundColor(Color.TRANSPARENT);
        switchArea.setOrientation(LinearLayout.HORIZONTAL);
        switchArea.setGravity(Gravity.CENTER_VERTICAL);

        TextView itemText = new TextView(activity);
        itemText.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 
            ViewGroup.LayoutParams.MATCH_PARENT));
        
        String displayText = languageChg.getFunctionText(functionName);
        itemText.setText(displayText);
        itemText.setTag(functionName);
        itemText.setTextColor(0xFFB7B7B7);
        itemText.setTextSize(TypedValue.COMPLEX_UNIT_PX, functionTextSizePx);
        itemText.setGravity(Gravity.CENTER_VERTICAL);
        int textPaddingPx = (int) (20 * displayDensity * 0.8f / 3);
        itemText.setPadding(textPaddingPx, 0, 0, (int) (10 * displayDensity * 0.8f / 3));
        switchArea.addView(itemText);
        itemRow.addView(switchArea);
        
        FontManager.setFont(itemText, FONT_TENACITY);

        LinearLayout expandArea = new LinearLayout(activity);
        expandArea.setLayoutParams(new LinearLayout.LayoutParams(
            expandWidthPx, ViewGroup.LayoutParams.MATCH_PARENT));
        expandArea.setBackgroundColor(Color.TRANSPARENT);
        expandArea.setGravity(Gravity.CENTER);

        ImageView arrowIcon = new ImageView(activity);
        if (originalArrowBitmap != null) {
            arrowIcon.setImageBitmap(originalArrowBitmap);
        }
        int arrowSizePx = (int) (50 * displayDensity * 0.8f / 3);
        LinearLayout.LayoutParams arrowParams = new LinearLayout.LayoutParams(arrowSizePx, arrowSizePx);
        arrowIcon.setLayoutParams(arrowParams);
        arrowIcon.setTag("arrow_" + functionName);
        expandArea.addView(arrowIcon);
        itemRow.addView(expandArea);

        itemContainer.addView(gradientView);
        itemContainer.addView(itemRow);

        LinearLayout expandPanel = new LinearLayout(activity);
        expandPanel.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0));
        expandPanel.setBackgroundColor(COLOR_EXPAND_BG);
        expandPanel.setVisibility(View.GONE);
        expandPanel.setOrientation(LinearLayout.VERTICAL);
        int panelPaddingPx = (int) (20 * displayDensity * 0.8f / 3);
        expandPanel.setPadding(panelPaddingPx, (int) (10 * displayDensity * 0.8f / 3), 
                              panelPaddingPx, (int) (30 * displayDensity * 0.8f / 3));
        expandPanel.setTag("panel_" + functionName);

        LinearLayout finalContainer = new LinearLayout(activity);
        finalContainer.setOrientation(LinearLayout.VERTICAL);
        finalContainer.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, functionItemHeightPx));
        
        finalContainer.addView(itemContainer);
        finalContainer.addView(expandPanel);

        setupFunctionItemClick(finalContainer, functionName);
        return finalContainer;
    }

    private void setupFunctionItemClick(final LinearLayout item, final String functionName) {
        FrameLayout itemContainer = (FrameLayout) item.getChildAt(0);
        LinearLayout itemRow = (LinearLayout) itemContainer.getChildAt(1);
        View switchArea = itemRow.getChildAt(0);
        View expandArea = itemRow.getChildAt(1);

        switchArea.setOnClickListener(v -> {
            boolean currentState = functionStates.get(functionName);
            if (functionName.equals("Scaffold")) {
                handleScaffoldClick(!currentState);
            } else {
                functionStates.put(functionName, !currentState);
                animateFunctionItemBackground(itemContainer, functionName);
                handleFunctionClick(functionName, !currentState);
            }
        });

        expandArea.setOnClickListener(v -> {
            if (!isClickEnabled) return;
            isClickEnabled = false;
            toggleExpandPanel(item, functionName);
            handler.postDelayed(() -> isClickEnabled = true, CLICK_DEBOUNCE_DELAY);
        });
    }

    private void handleScaffoldClick(boolean newState) {
        String functionName = "Scaffold";
        functionStates.put(functionName, newState);
        
        for (int i = 0; i < contentArea.getChildCount(); i++) {
            View child = contentArea.getChildAt(i);
            if (child instanceof LinearLayout) {
                LinearLayout item = (LinearLayout) child;
                FrameLayout itemContainer = (FrameLayout) item.getChildAt(0);
                LinearLayout itemRow = (LinearLayout) itemContainer.getChildAt(1);
                TextView textView = (TextView) itemRow.findViewWithTag(functionName);
                if (textView != null) {
                    animateFunctionItemBackground(itemContainer, functionName);
                    if (newState) {
                        Log.d("TestUi6", "Scaffold 打开");
                        BlockCount.Startall();
                    } else {
                        Log.d("TestUi6", "Scaffold 关闭");
                        BlockCount.Stopall();
                        DynamicIsland.showWatermarkAnimation(false, functionName);
                    }
                    break;
                }
            }
        }
    }

    public void animateFunctionItemBackground(final FrameLayout itemContainer, String functionName) {
        boolean currentState = functionStates.get(functionName);
        
        LinearLayout itemRow = (LinearLayout) itemContainer.getChildAt(1);
        TextView functionTextView = (TextView) itemRow.findViewWithTag(functionName);
        ImageView arrowIcon = itemRow.findViewWithTag("arrow_" + functionName);

        if (functionTextView == null) return;

        int currentTextColor = functionTextView.getCurrentTextColor();
        int targetTextColor = currentState ? Color.WHITE : 0xFFB7B7B7;
        
        ValueAnimator textColorAnim = ValueAnimator.ofArgb(currentTextColor, targetTextColor);
        textColorAnim.setDuration(ANIM_DURATION);
        textColorAnim.addUpdateListener(animation -> 
            functionTextView.setTextColor((int) animation.getAnimatedValue()));

        UiColorModule.TextureGradientView gradientView = 
            itemContainer.findViewWithTag("gradient_" + functionName);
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

    private void toggleExpandPanel(final LinearLayout item, String functionName) {
        final LinearLayout expandPanel = (LinearLayout) item.getChildAt(1);
        if (expandPanel == null) return;

        FrameLayout itemContainer = (FrameLayout) item.getChildAt(0);
        LinearLayout itemRow = (LinearLayout) itemContainer.getChildAt(1);

        ImageView arrowIcon = itemRow.findViewWithTag("arrow_" + functionName);
        TextView functionTextView = (TextView) itemRow.findViewWithTag(functionName);
        if (arrowIcon == null || functionTextView == null) return;

        boolean isFunctionEnabled = functionStates.getOrDefault(functionName, false);
        boolean isExpanded = expandStates.getOrDefault(functionName, false);
        
        expandStates.put(functionName, !isExpanded);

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
            isExpanded ? expandPanelHeightPx : 0, 
            isExpanded ? 0 : expandPanelHeightPx
        );
        heightAnim.setDuration(ANIM_DURATION);

        heightAnim.addUpdateListener(animation -> {
            int height = (int) animation.getAnimatedValue();
            ViewGroup.LayoutParams panelParams = expandPanel.getLayoutParams();
            panelParams.height = height;
            expandPanel.setLayoutParams(panelParams);

            ViewGroup.LayoutParams itemParams = item.getLayoutParams();
            itemParams.height = functionItemHeightPx + height;
            item.setLayoutParams(itemParams);
        });

        heightAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationStart(Animator animation) {
                if (!isExpanded) {
                    expandPanel.setVisibility(View.VISIBLE);
                    if (expandPanel.getChildCount() == 0) {
                        TextView content = new TextView(activity);
                        content.setText(functionName + " 设置选项");
                        content.setTextColor(Color.WHITE);
                        content.setTextSize(TypedValue.COMPLEX_UNIT_PX, expandPanelTextSizePx);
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

    private void handleFunctionClick(String functionName, boolean isEnabled) {
        Log.d("Function", functionName + " " + (isEnabled ? "启用" : "禁用"));
        if (!functionName.equals("Scaffold")) {
            DynamicIsland.showWatermarkAnimation(isEnabled, functionName);
        }
    }

    private void setupDragListener() {
        dragAreaContainer.setOnTouchListener(new View.OnTouchListener() {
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
        int collapsedHeight = dragAreaHeightPx + (borderWidthPx * 2);
        ValueAnimator animator = ValueAnimator.ofInt(layoutParams.height, collapsedHeight);
        animator.addUpdateListener(animation -> {
            layoutParams.height = (int) animation.getAnimatedValue();
            windowManager.updateViewLayout(mainContainer, layoutParams);
        });
        animator.setDuration(ANIM_DURATION).start();
        isCollapsed = true;
    }

    private void expand() {
        int expandedHeight = mainContainerHeightPx + (borderWidthPx * 2);
        ValueAnimator animator = ValueAnimator.ofInt(layoutParams.height, expandedHeight);
        animator.addUpdateListener(animation -> {
            layoutParams.height = (int) animation.getAnimatedValue();
            windowManager.updateViewLayout(mainContainer, layoutParams);
        });
        animator.setDuration(ANIM_DURATION).start();
        isCollapsed = false;
    }

    private void toggleCollapse() {
        if (isCollapsed) expand(); else collapse();
    }

    public void toggleVisibility() {
        long now = SystemClock.uptimeMillis();
        if (now - lastActionTime >= ACTION_DELAY_MS) {
            activity.runOnUiThread(() -> {
                if (isShowing) startDismissAnimation(); else startShowAnimation();
            });
            lastActionTime = now;
        }
    }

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
            animationManager.showFromCenter(mainContainer, layoutParams, animationResult -> {
                isShowing = true;
            });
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

    public SavedState getSavedState() {
        return new SavedState(isCollapsed, functionStates, expandStates, 
                             layoutParams != null ? layoutParams.x : 0,
                             layoutParams != null ? layoutParams.y : 0);
    }

    public void restoreState(SavedState savedState) {
        if (savedState == null) return;
        
        this.isCollapsed = savedState.isCollapsed;
        this.functionStates.clear();
        this.functionStates.putAll(savedState.functionStates);
        this.expandStates.clear();
        this.expandStates.putAll(savedState.expandStates);
        
        activity.runOnUiThread(() -> {
            if (contentArea != null && contentArea.getChildCount() > 0) {
                for (String functionName : FUNCTION_NAMES) {
                    restoreFunctionItemState(functionName);
                }
                
                if (layoutParams != null) {
                    layoutParams.x = savedState.windowX;
                    layoutParams.y = savedState.windowY;
                    windowManager.updateViewLayout(mainContainer, layoutParams);
                }
                
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (isCollapsed) {
                            layoutParams.height = dragAreaHeightPx + (borderWidthPx * 2);
                        } else {
                            layoutParams.height = mainContainerHeightPx + (borderWidthPx * 2);
                        }
                        windowManager.updateViewLayout(mainContainer, layoutParams);
                    }
                }, 100);
                
                ensureBorderGradient();
            }
        });
    }

    private void restoreFunctionItemState(String functionName) {
        for (int i = 0; i < contentArea.getChildCount(); i++) {
            View child = contentArea.getChildAt(i);
            if (!(child instanceof LinearLayout)) continue;
            
            LinearLayout item = (LinearLayout) child;
            FrameLayout itemContainer = (FrameLayout) item.getChildAt(0);
            LinearLayout itemRow = (LinearLayout) itemContainer.getChildAt(1);
            
            TextView textView = itemRow.findViewWithTag(functionName);
            if (textView == null) continue;
            
            Boolean functionState = functionStates.get(functionName);
            if (functionState != null) {
                UiColorModule.TextureGradientView gradientView = 
                    itemContainer.findViewWithTag("gradient_" + functionName);
                if (gradientView != null) {
                    if (functionState) {
                        gradientView.setVisibility(View.VISIBLE);
                        gradientView.setAlpha(1f);
                        itemRow.setBackgroundColor(Color.TRANSPARENT);
                    } else {
                        gradientView.setVisibility(View.GONE);
                        gradientView.setAlpha(0f);
                        itemRow.setBackgroundColor(COLOR_BG_DARK);
                    }
                }
                
                textView.setTextColor(functionState ? Color.WHITE : 0xFFB7B7B7);
                
                ImageView arrowIcon = itemRow.findViewWithTag("arrow_" + functionName);
                if (arrowIcon != null) {
                    if (functionState && whiteArrowBitmap != null) {
                        arrowIcon.setImageBitmap(whiteArrowBitmap);
                    } else if (!functionState && originalArrowBitmap != null) {
                        arrowIcon.setImageBitmap(originalArrowBitmap);
                    }
                }
            }
            
            Boolean expandState = expandStates.get(functionName);
            LinearLayout expandPanel = (LinearLayout) item.getChildAt(1);
            if (expandState != null && expandPanel != null) {
                if (expandState) {
                    ViewGroup.LayoutParams panelParams = expandPanel.getLayoutParams();
                    panelParams.height = expandPanelHeightPx;
                    expandPanel.setLayoutParams(panelParams);
                    expandPanel.setVisibility(View.VISIBLE);
                    
                    ViewGroup.LayoutParams itemParams = item.getLayoutParams();
                    itemParams.height = functionItemHeightPx + expandPanelHeightPx;
                    item.setLayoutParams(itemParams);
                    
                    if (expandPanel.getChildCount() == 0) {
                        TextView content = new TextView(activity);
                        content.setText(functionName + " 设置选项");
                        content.setTextColor(Color.WHITE);
                        content.setTextSize(TypedValue.COMPLEX_UNIT_PX, expandPanelTextSizePx);
                        try {
                            FontManager.setFont(content, FONT_TENACITY);
                        } catch (Exception e) {
                            Log.e("TestUi5", "扩展面板字体应用失败: " + e.getMessage());
                        }
                        expandPanel.addView(content);
                    }
                } else {
                    expandPanel.setVisibility(View.GONE);
                }
            }
            break;
        }
    }

    @Override
    public void updateAllFunctionTexts() {
        activity.runOnUiThread(() -> {
            if (contentArea == null) return;
            for (int i = 0; i < contentArea.getChildCount(); i++) {
                View child = contentArea.getChildAt(i);
                if (!(child instanceof LinearLayout)) continue;
                LinearLayout item = (LinearLayout) child;
                FrameLayout itemContainer = (FrameLayout) item.getChildAt(0);
                if (itemContainer == null) continue;
                LinearLayout itemRow = (LinearLayout) itemContainer.getChildAt(1);
                if (itemRow == null) continue;
                for (String functionName : FUNCTION_NAMES) {
                    TextView textView = (TextView) itemRow.findViewWithTag(functionName);
                    if (textView != null) {
                        String newText = languageChg.getFunctionText(functionName);
                        textView.setText(newText);
                        break;
                    }
                }
            }
        });
    }

    public void destroy() {
        LanguageChg.unregisterUI(this);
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