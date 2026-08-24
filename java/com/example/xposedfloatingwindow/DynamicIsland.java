package com.example.xposedfloatingwindow;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.ApplicationMediaCapabilities;
import android.os.Handler;
import android.os.Looper;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

public class DynamicIsland {
    private static final int COLOR_DRAG_AREA = 0xFFF2BCA7;
    
    // 使用dp单位的常量（已按比例缩小）
    private static final int BOX_HEIGHT_DP = 30; // 原90px
    private static final int ANIMATION_DURATION = 300;
    private static final int DISPLAY_DURATION = 3000;
    private static final int TEXT_ITEM_SPACING_DP = 2; // 原3px
    private static final float NORMAL_CORNER_RADIUS_DP = 25f; // 原25px
    private static final float ANIMATION_CORNER_RADIUS_DP = 15f; // 原15px
    private static final int MAX_MERGED_BOXES = 3;
    private static final int CONTAINER_MARGIN_TOP_DP = 15; // 原50px
    private static final int PADDING_DP = 3; // 原5px
    private static final int IMAGE_SIZE_DP = 30; // 原85px
    private static final int TOGGLE_IMAGE_SIZE_DP = 50; // 原100px
    private static final int MERGED_IMAGE_SIZE_DP = 40; // 原80px
    private static final int TEXT_PADDING_DP = 3; // 原5px
    private static final int DIVIDER_MARGIN_DP = 3; // 原5px
    private static final int EVENT_PADDING_DP = 8; // 原15px
    private static final int EVENT_VERTICAL_PADDING_DP = 3; // 原10px
    private static final int TEXT_CONTAINER_PADDING_DP = 3; // 原10px
    private static final int TEXT_CONTAINER_VERTICAL_PADDING_DP = 3; // 原5px

    private static LinearLayout container;
    private static FrameLayout animationContainer;
    private static Activity currentActivity;
    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static WindowManager windowManager;
    private static WindowManager.LayoutParams containerParams;
    private static WindowManager.LayoutParams animationContainerParams;
    private static final Queue<AnimationEvent> eventQueue = new LinkedList<>();
    private static boolean isProcessingQueue = false;
    private static MergedAnimationBox currentMergedBox;
    private static boolean isAnimating = false;
    private static AnimatorSet currentDismissAnimator;
    private static boolean isClickEnabled = true;
    private static final Handler clickHandler = new Handler(Looper.getMainLooper());
    private static final long CLICK_DEBOUNCE_DELAY = 300;
    private static TestUi testUi;
    // 在类的开头添加这些变量
private static FpsShowing fpsMonitor;
private static TextView fpsTextView;
   private static TextView latencyTextView;
private static boolean isFpsMonitoring = false;
private static long currentLatency = 0;
    
    public static void init(Activity activity) {
    android.util.Log.d("fpstest", "DynamicIsland.init 被调用");
    currentActivity = activity;
    windowManager = (WindowManager) activity.getSystemService(Context.WINDOW_SERVICE);
    create(activity);
    testUi = new TestUi(activity);
    initFpsMonitoring();
    
    // 立即启动FPS监控
    android.util.Log.d("fpstest", "立即启动FPS监控");
    startFpsMonitoring();
}

    public static void create(Activity activity) {
        currentActivity = activity;
        try {
            if (windowManager == null) windowManager = (WindowManager) activity.getSystemService(Context.WINDOW_SERVICE);
            cleanupViews();
            container = createMainContainer(activity);
            animationContainer = new FrameLayout(activity);
            animationContainer.setVisibility(View.GONE);
            setupWindowParams();
            windowManager.addView(container, containerParams);
            windowManager.addView(animationContainer, animationContainerParams);
        } catch (Exception e) { e.printStackTrace(); }
    }

    private static void cleanupViews() {
        if (container != null && container.getParent() != null) windowManager.removeView(container);
        if (animationContainer != null && animationContainer.getParent() != null) windowManager.removeView(animationContainer);
    }

    
    
   // 修改 initFpsMonitoring 方法
private static void initFpsMonitoring() {
    fpsMonitor = FpsShowing.getInstance();
}

private static void startFpsMonitoring() {
    if (isFpsMonitoring) {
        return;
    }
    
    if (fpsMonitor == null) {
        initFpsMonitoring();
        if (fpsMonitor == null) {
            return;
        }
    }
    
    if (currentActivity == null || currentActivity.isFinishing()) {
        return;
    }
    
    if (fpsMonitor.isMonitoring()) {
        fpsMonitor.stopMonitoring();
    }
    
    if (fpsTextView != null) {
        fpsTextView.setText("FPS: 0");
    }
    
    fpsMonitor.startMonitoring(new FpsShowing.FpsUpdateListener() {
        @Override
        public void onFpsUpdated(final int fps) {
            if (currentActivity == null || currentActivity.isFinishing()) {
                return;
            }
            
            if (Looper.myLooper() == Looper.getMainLooper()) {
                updateFpsText(fps);
            } else {
                currentActivity.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        updateFpsText(fps);
                    }
                });
            }
        }
    });
    
    isFpsMonitoring = true;
}

private static void updateFpsText(int fps) {
    try {
        if (fpsTextView != null) {
            String fpsText = fps + "fps";
            fpsTextView.setText(fpsText);
        }
    } catch (Exception e) {
        // 忽略异常
    }
}

public static void setVisible(boolean visible) {
    if (currentActivity == null || currentActivity.isFinishing()) {
        return;
    }
    
    handler.post(() -> {
        if (container != null) {
            container.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
        
        if (animationContainer != null) {
            animationContainer.setVisibility(View.GONE);
        }
        
        if (visible) {
            if (fpsMonitor == null) {
                initFpsMonitoring();
            }
            
            if (fpsMonitor != null) {
                if (!fpsMonitor.isMonitoring()) {
                    startFpsMonitoring();
                } else {
                    fpsMonitor.forceUpdateFps(fpsMonitor.isMonitoring() ? 0 : 60);
                }
            }
        } else {
            stopFpsMonitoring();
        }
    });
}

private static void stopFpsMonitoring() {
    if (fpsMonitor != null) {
        fpsMonitor.stopMonitoring();
    }
    isFpsMonitoring = false;
}
    
    
    private static void setupWindowParams() {
        int boxHeightPx = dpToPx(BOX_HEIGHT_DP);
        
        containerParams = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, boxHeightPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | 
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE |
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS |
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        );
        containerParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        containerParams.y = dpToPx(CONTAINER_MARGIN_TOP_DP);
        
        animationContainerParams = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | 
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE |
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS |
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        );
        animationContainerParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        animationContainerParams.y = dpToPx(CONTAINER_MARGIN_TOP_DP) + dpToPx(-15);
    }

    private static LinearLayout createMainContainer(Activity activity) {
        LinearLayout mainContainer = new LinearLayout(activity);
        mainContainer.setOrientation(LinearLayout.HORIZONTAL);
        mainContainer.setGravity(Gravity.CENTER_VERTICAL);
        mainContainer.setBackground(new GradientDrawable() {{
            setColor(Color.argb(100, 0, 0, 0));
            setCornerRadius(dpToPx(NORMAL_CORNER_RADIUS_DP));
        }});
        mainContainer.setPadding(dpToPx(PADDING_DP), dpToPx(PADDING_DP), dpToPx(PADDING_DP), dpToPx(PADDING_DP));
        
        LinearLayout imageContainer = new LinearLayout(activity);
        imageContainer.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        imageContainer.setGravity(Gravity.CENTER_VERTICAL);
        
        ImageView imageView = new ImageView(activity);
        imageView.setLayoutParams(new LinearLayout.LayoutParams(dpToPx(IMAGE_SIZE_DP), dpToPx(IMAGE_SIZE_DP)));
        
        Bitmap bitmap = loadImageFromAssets(activity, "png/image.png");
        if (bitmap != null) {
            imageView.setImageBitmap(bitmap);
            imageView.setColorFilter(COLOR_DRAG_AREA, PorterDuff.Mode.SRC_IN);
        }
        
        // 添加点击监听器
        imageView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleContainerClick();
            }
        });
        
        imageContainer.addView(imageView);
        mainContainer.addView(imageContainer);
        
        LinearLayout textContainer = new LinearLayout(activity);
        textContainer.setOrientation(LinearLayout.HORIZONTAL);
        textContainer.setGravity(Gravity.CENTER_VERTICAL);
        
        textContainer.addView(createTextView(activity, "Opai", COLOR_DRAG_AREA, dpToPx(TEXT_PADDING_DP)));
        textContainer.addView(createDivider(activity, dpToPx(DIVIDER_MARGIN_DP)));
        textContainer.addView(createTextView(activity, "Username", Color.WHITE, dpToPx(TEXT_PADDING_DP)));
        textContainer.addView(createDivider(activity, dpToPx(DIVIDER_MARGIN_DP)));
        fpsTextView = createTextView(activity, "FPS: --", Color.WHITE, dpToPx(TEXT_PADDING_DP));
textContainer.addView(fpsTextView);
        textContainer.addView(createDivider(activity, dpToPx(DIVIDER_MARGIN_DP)));
            latencyTextView = createTextView(activity, "--ms", Color.WHITE, dpToPx(TEXT_PADDING_DP));
    textContainer.addView(latencyTextView);
    
        mainContainer.addView(textContainer);
        return mainContainer;
    }
    
    // 添加点击处理方法
    private static void handleContainerClick() {
        if (!isClickEnabled || currentActivity == null || currentActivity.isFinishing()) {
            return;
        }
        
        isClickEnabled = false;
        
        // 调用TestUi的toggleVisibility方法
        if (testUi != null) {
            testUi.toggleVisibility();
        }
        
        // 设置点击防抖
        clickHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                isClickEnabled = true;
            }
        }, CLICK_DEBOUNCE_DELAY);
    }

    public static void showWatermarkAnimation(boolean isTurningOn, String functionName) {
    if (currentActivity == null || currentActivity.isFinishing()) return;
    if (currentDismissAnimator != null && currentDismissAnimator.isRunning()) {
        currentDismissAnimator.cancel();
        currentDismissAnimator = null;
    }
    eventQueue.offer(new AnimationEvent(isTurningOn, functionName)); // 传递功能名称
    processNextEvent();
}

    private static void processNextEvent() {
        if (isProcessingQueue || eventQueue.isEmpty()) return;
        isProcessingQueue = true;
        AnimationEvent event = eventQueue.poll();
        handler.post(() -> {
            try { handleAnimationEvent(event.isTurningOn, event.functionName); } 
            finally { 
                isProcessingQueue = false; 
                if (!eventQueue.isEmpty()) handler.postDelayed(() -> processNextEvent(), 100);
            }
        });
    }

    
    
    // 新增：更新网络延迟显示的方法
public static void updateNetworkLatency(long latency) {
    currentLatency = latency;
    if (currentActivity == null || currentActivity.isFinishing()) {
        return;
    }
    
    currentActivity.runOnUiThread(new Runnable() {
        @Override
        public void run() {
            if (latencyTextView != null) {
                String latencyText;
                if (latency > 500) {
                    latencyText = "500+ms"; // 大于500ms显示500+ms
                } else {
                    latencyText = latency + "ms";
                }
                latencyTextView.setText(latencyText);
                latencyTextView.setTextColor(Color.WHITE);
            }
        }
    });
}



// 新增：检查DynamicIsland是否已初始化
public static boolean isInitialized() {
    return currentActivity != null && !currentActivity.isFinishing();
}

// 新增：获取当前延迟
public static long getCurrentLatency() {
    return currentLatency;
}
    
    
    private static void handleAnimationEvent(boolean isTurningOn, String functionName) {
        if (isAnimating && currentMergedBox != null) {
            eventQueue.offer(new AnimationEvent(isTurningOn, functionName));
            return;
        }
        if (currentMergedBox != null && currentMergedBox.box.getParent() != null) {
            if (currentMergedBox.getBoxCount() >= MAX_MERGED_BOXES) {
                currentMergedBox.removeOldestEventAndAddNew(isTurningOn,functionName);
                return;
            } else {
                currentMergedBox.addEvent(isTurningOn,functionName);
                currentMergedBox.expandToShowNewEvent();
                return;
            }
        }
        createMergedBox(isTurningOn,functionName);
    }

    private static void createMergedBox(boolean isTurningOn, String functionName) {
    if (currentMergedBox != null && currentMergedBox.box.getParent() != null) animationContainer.removeView(currentMergedBox.box);
    currentMergedBox = new MergedAnimationBox(currentActivity, isTurningOn, functionName); // 传递功能名称
        FrameLayout.LayoutParams mergedParams = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mergedParams.topMargin = dpToPx(CONTAINER_MARGIN_TOP_DP);
        currentMergedBox.box.setLayoutParams(mergedParams);
        animationContainer.addView(currentMergedBox.box);
        container.setVisibility(View.GONE);
        animationContainer.setVisibility(View.VISIBLE);
        currentMergedBox.startSingleAnimation();
    }

    private static Bitmap createToggleBitmap(boolean isOn, int colorOn) {
        int width = dpToPx(170), height = dpToPx(170);
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint();
        paint.setAntiAlias(true);

        int trackWidth = dpToPx(140), trackHeight = dpToPx(70), trackCornerRadius = dpToPx(35);
        RectF trackRect = new RectF((width - trackWidth) / 2f, (height - trackHeight) / 2f, (width + trackWidth) / 2f, (height + trackHeight) / 2f);

        if (isOn) {
            paint.setColor(colorOn);
            canvas.drawRoundRect(trackRect, trackCornerRadius, trackCornerRadius, paint);
        } else {
            paint.setColor(0xAA222222);
            Paint strokePaint = new Paint();
            strokePaint.setAntiAlias(true);
            strokePaint.setColor(0x88FFFFFF);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(dpToPx(3f));
            canvas.drawRoundRect(trackRect, trackCornerRadius, trackCornerRadius, paint);
            canvas.drawRoundRect(trackRect, trackCornerRadius, trackCornerRadius, strokePaint);
        }

        int knobDiameter = dpToPx(50);
        int knobX = isOn ? (int) (trackRect.right - knobDiameter / 2f - dpToPx(5)) : (int) (trackRect.left + knobDiameter / 2f + dpToPx(5));
        int knobY = height / 2;

        if (isOn) {
            paint.setColor(0x88000000);
            canvas.drawCircle(knobX, knobY, knobDiameter / 2f, paint);
        } else {
            Paint strokePaint = new Paint();
            strokePaint.setAntiAlias(true);
            strokePaint.setColor(0x88FFFFFF);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(dpToPx(2f));
            paint.setColor(0x88FFFFFF);
            canvas.drawCircle(knobX, knobY, knobDiameter / 2f, paint);
            canvas.drawCircle(knobX, knobY, knobDiameter / 2f, strokePaint);
        }
        return bitmap;
    }

   private static class AnimationEvent {
    final boolean isTurningOn;
    final String functionName; // 添加功能名称字段
    
    AnimationEvent(boolean isTurningOn, String functionName) {
        this.isTurningOn = isTurningOn;
        this.functionName = functionName; // 保存功能名称
    }
}

 private static class AnimationBox {
    LinearLayout box;
    boolean isOn;
    String functionName; // 添加功能名称字段
    
    AnimationBox(Activity activity, boolean isOn, String functionName) {
        this.isOn = isOn;
        this.functionName = functionName; // 保存功能名称
        this.box = createBox(activity, isOn, functionName);
    }
        
        private LinearLayout createBox(Activity activity, boolean isOn, String functionName) {
            LinearLayout box = new LinearLayout(activity);
            box.setOrientation(LinearLayout.HORIZONTAL);
            box.setGravity(Gravity.CENTER_VERTICAL);
            box.setBackground(new GradientDrawable() {{ 
                setColor(Color.argb(100, 0, 0, 0)); 
                setCornerRadius(dpToPx(ANIMATION_CORNER_RADIUS_DP)); 
            }});
            box.setPadding(dpToPx(PADDING_DP), dpToPx(PADDING_DP), dpToPx(PADDING_DP), dpToPx(PADDING_DP));
            
            ImageView imageView = new ImageView(activity);
            imageView.setLayoutParams(new LinearLayout.LayoutParams(dpToPx(TOGGLE_IMAGE_SIZE_DP), dpToPx(TOGGLE_IMAGE_SIZE_DP)));
            Bitmap toggleBitmap = createToggleBitmap(isOn, COLOR_DRAG_AREA);
            if (toggleBitmap != null) imageView.setImageBitmap(toggleBitmap);
            box.addView(imageView);
            
            LinearLayout textContainer = new LinearLayout(activity);
            textContainer.setOrientation(LinearLayout.VERTICAL);
            textContainer.setGravity(Gravity.CENTER_VERTICAL);
            textContainer.setPadding(dpToPx(TEXT_CONTAINER_PADDING_DP), dpToPx(TEXT_CONTAINER_VERTICAL_PADDING_DP), 
                                   dpToPx(TEXT_CONTAINER_PADDING_DP), dpToPx(TEXT_CONTAINER_VERTICAL_PADDING_DP));
            
            TextView titleText = new TextView(activity);
            titleText.setText("Module Toggled");
            titleText.setTextColor(Color.WHITE);
            titleText.setTextSize(16);
            titleText.setPadding(0, 0, 0, dpToPx(TEXT_ITEM_SPACING_DP));
            titleText.setGravity(Gravity.START);
            textContainer.addView(titleText);
            
            TextView statusText = new TextView(activity);
        statusText.setTextSize(14);
        statusText.setGravity(Gravity.START);
        String baseText = functionName + " has been "; // 使用传入的功能名称
        String statusWord = isOn ? "enabled" : "disabled";
        String fullText = baseText + statusWord;
        SpannableString spannable = new SpannableString(fullText);
        spannable.setSpan(new ForegroundColorSpan(Color.WHITE), 0, baseText.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        int statusColor = isOn ? Color.GREEN : Color.RED;
        spannable.setSpan(new ForegroundColorSpan(statusColor), baseText.length(), fullText.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        statusText.setText(spannable);
            textContainer.addView(statusText);
            
            box.addView(textContainer);
            return box;
        }
    }

    private static class MergedAnimationBox extends AnimationBox {
        LinearLayout mainLayout;
        List<LinearLayout> eventLayouts = new ArrayList<>();
        List<Boolean> eventStates = new ArrayList<>();
        private AnimatorSet currentAnimatorSet;
        
        MergedAnimationBox(Activity activity, boolean firstEvent, String functionName) {
        super(activity, firstEvent, functionName); // 传递功能名称
        this.box = createMergedBox(activity);
        addEvent(firstEvent, functionName);
    }
        
        int getBoxCount() { return eventLayouts.size(); }
        
        private LinearLayout createMergedBox(Activity activity) {
            LinearLayout mainBox = new LinearLayout(activity);
            mainBox.setOrientation(LinearLayout.VERTICAL);
            mainBox.setGravity(Gravity.CENTER);
            mainBox.setBackground(new GradientDrawable() {{ 
                setColor(Color.argb(100, 0, 0, 0)); 
                setCornerRadius(dpToPx(ANIMATION_CORNER_RADIUS_DP)); 
            }});
            mainLayout = new LinearLayout(activity);
            mainLayout.setOrientation(LinearLayout.VERTICAL);
            mainBox.addView(mainLayout);
            return mainBox;
        }
        
        void addEvent(boolean isOn, String functionName) {
        eventStates.add(isOn);
        LinearLayout eventLayout = createEventLayout(currentActivity, isOn, functionName);
        eventLayout.setAlpha(0f);
        eventLayouts.add(eventLayout);
        mainLayout.addView(eventLayout);
    }
        
        void removeOldestEventAndAddNew(boolean newState, String functionName) {
        if (eventLayouts.isEmpty()) return;
        LinearLayout oldestEvent = eventLayouts.remove(0);
        eventStates.remove(0);
        mainLayout.removeView(oldestEvent);
        addEvent(newState, functionName);
        expandToShowNewEvent();
    }
        
        void expandToShowNewEvent() {
            if (eventLayouts.isEmpty()) return;
            isAnimating = true;
            final LinearLayout newEventLayout = eventLayouts.get(eventLayouts.size() - 1);
            newEventLayout.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            final int targetHeight = newEventLayout.getMeasuredHeight();
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) newEventLayout.getLayoutParams();
            params.height = 0;
            newEventLayout.setLayoutParams(params);
            newEventLayout.setAlpha(0f);
            
            ValueAnimator heightAnim = ValueAnimator.ofInt(0, targetHeight);
            heightAnim.setDuration(ANIMATION_DURATION);
            heightAnim.setInterpolator(new AccelerateDecelerateInterpolator());
            heightAnim.addUpdateListener(animation -> {
                int height = (int) animation.getAnimatedValue();
                LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) newEventLayout.getLayoutParams();
                p.height = height;
                newEventLayout.setLayoutParams(p);
                FrameLayout.LayoutParams containerParams = (FrameLayout.LayoutParams) box.getLayoutParams();
                containerParams.height = calculateTotalHeight();
                box.setLayoutParams(containerParams);
            });
            
            ValueAnimator alphaAnim = ValueAnimator.ofFloat(0f, 1f);
            alphaAnim.setDuration(ANIMATION_DURATION);
            alphaAnim.addUpdateListener(animation -> newEventLayout.setAlpha((float) animation.getAnimatedValue()));
            
            AnimatorSet set = new AnimatorSet();
            set.playTogether(heightAnim, alphaAnim);
            set.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    isAnimating = false;
                    handler.postDelayed(() -> startDismissAnimation(), DISPLAY_DURATION);
                    processNextEvent();
                }
                @Override
                public void onAnimationCancel(Animator animation) {
                    isAnimating = false;
                    LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) newEventLayout.getLayoutParams();
                    p.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    newEventLayout.setLayoutParams(p);
                    newEventLayout.setAlpha(1f);
                    FrameLayout.LayoutParams containerParams = (FrameLayout.LayoutParams) box.getLayoutParams();
                    containerParams.height = calculateTotalHeight();
                    box.setLayoutParams(containerParams);
                }
            });
            set.start();
        }
        
        void startSingleAnimation() {
            if (eventLayouts.isEmpty()) return;
            isAnimating = true;
            final LinearLayout eventLayout = eventLayouts.get(0);
            eventLayout.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            final int targetHeight = eventLayout.getMeasuredHeight();
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) eventLayout.getLayoutParams();
            params.height = 0;
            eventLayout.setLayoutParams(params);
            eventLayout.setAlpha(0f);
            
            ValueAnimator heightAnim = ValueAnimator.ofInt(0, targetHeight);
            heightAnim.setDuration(ANIMATION_DURATION);
            heightAnim.setInterpolator(new AccelerateDecelerateInterpolator());
            heightAnim.addUpdateListener(animation -> {
                int height = (int) animation.getAnimatedValue();
                LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) eventLayout.getLayoutParams();
                p.height = height;
                eventLayout.setLayoutParams(p);
                FrameLayout.LayoutParams containerParams = (FrameLayout.LayoutParams) box.getLayoutParams();
                containerParams.height = calculateTotalHeight();
                box.setLayoutParams(containerParams);
            });
            
            ValueAnimator alphaAnim = ValueAnimator.ofFloat(0f, 1f);
            alphaAnim.setDuration(ANIMATION_DURATION);
            alphaAnim.addUpdateListener(animation -> eventLayout.setAlpha((float) animation.getAnimatedValue()));
            
            AnimatorSet set = new AnimatorSet();
            set.playTogether(heightAnim, alphaAnim);
            set.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    isAnimating = false;
                    handler.postDelayed(() -> startDismissAnimation(), DISPLAY_DURATION);
                    processNextEvent();
                }
                @Override
                public void onAnimationCancel(Animator animation) {
                    isAnimating = false;
                    LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) eventLayout.getLayoutParams();
                    p.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    eventLayout.setLayoutParams(p);
                    eventLayout.setAlpha(1f);
                    FrameLayout.LayoutParams containerParams = (FrameLayout.LayoutParams) box.getLayoutParams();
                    containerParams.height = calculateTotalHeight();
                    box.setLayoutParams(containerParams);
                }
            });
            set.start();
        }
        
        void startDismissAnimation() {
            isAnimating = true;
            collapseEventsSequentially(eventLayouts.size() - 1);
        }
        
        private void collapseEventsSequentially(final int index) {
            if (index < 0) { collapseToOriginal(); return; }
            final LinearLayout eventLayout = eventLayouts.get(index);
            if (eventLayout.getAlpha() == 0f) { collapseEventsSequentially(index - 1); return; }
            
            ValueAnimator heightAnim = ValueAnimator.ofInt(eventLayout.getHeight(), 0);
            heightAnim.setDuration(ANIMATION_DURATION);
            heightAnim.setInterpolator(new AccelerateDecelerateInterpolator());
            heightAnim.addUpdateListener(animation -> {
                int height = (int) animation.getAnimatedValue();
                LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) eventLayout.getLayoutParams();
                p.height = height;
                eventLayout.setLayoutParams(p);
                FrameLayout.LayoutParams containerParams = (FrameLayout.LayoutParams) box.getLayoutParams();
                containerParams.height = calculateTotalHeight();
                box.setLayoutParams(containerParams);
            });
            
            ValueAnimator alphaAnim = ValueAnimator.ofFloat(1f, 0f);
            alphaAnim.setDuration(ANIMATION_DURATION);
            alphaAnim.addUpdateListener(animation -> eventLayout.setAlpha((float) animation.getAnimatedValue()));
            
            AnimatorSet set = new AnimatorSet();
            set.playTogether(heightAnim, alphaAnim);
            set.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) { collapseEventsSequentially(index - 1); }
                @Override
                public void onAnimationCancel(Animator animation) {
                    LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) eventLayout.getLayoutParams();
                    p.height = 0;
                    eventLayout.setLayoutParams(p);
                    eventLayout.setAlpha(0f);
                    FrameLayout.LayoutParams containerParams = (FrameLayout.LayoutParams) box.getLayoutParams();
                    containerParams.height = calculateTotalHeight();
                    box.setLayoutParams(containerParams);
                }
            });
            currentDismissAnimator = set;
            set.start();
        }
        
        private void collapseToOriginal() {
            ValueAnimator heightAnim = ValueAnimator.ofInt(box.getHeight(), dpToPx(BOX_HEIGHT_DP));
            heightAnim.setDuration(ANIMATION_DURATION);
            heightAnim.setInterpolator(new AccelerateDecelerateInterpolator());
            heightAnim.addUpdateListener(animation -> {
                int height = (int) animation.getAnimatedValue();
                FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) box.getLayoutParams();
                p.height = height;
                box.setLayoutParams(p);
            });
            
            ValueAnimator alphaAnim = ValueAnimator.ofFloat(1f, 0f);
            alphaAnim.setDuration(ANIMATION_DURATION);
            alphaAnim.addUpdateListener(animation -> box.setAlpha((float) animation.getAnimatedValue()));
            
            AnimatorSet set = new AnimatorSet();
            set.playTogether(heightAnim, alphaAnim);
            set.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    isAnimating = false;
                    currentDismissAnimator = null;
                    handler.post(() -> {
                        if (box.getParent() != null) animationContainer.removeView(box);
                        currentMergedBox = null;
                        if (animationContainer.getChildCount() == 0) {
                            animationContainer.setVisibility(View.GONE);
                            container.setVisibility(View.VISIBLE);
                        }
                        processNextEvent();
                    });
                }
                @Override
                public void onAnimationCancel(Animator animation) {
                    currentDismissAnimator = null;
                    isAnimating = false;
                    FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) box.getLayoutParams();
                    p.height = dpToPx(BOX_HEIGHT_DP);
                    box.setLayoutParams(p);
                    box.setAlpha(0f);
                    handler.post(() -> {
                        if (box.getParent() != null) animationContainer.removeView(box);
                        currentMergedBox = null;
                        if (animationContainer.getChildCount() == 0) {
                            animationContainer.setVisibility(View.GONE);
                            container.setVisibility(View.VISIBLE);
                        }
                    });
                }
            });
            currentDismissAnimator = set;
            set.start();
        }
        
        private int calculateTotalHeight() {
            int totalHeight = 0;
            for (LinearLayout layout : eventLayouts) if (layout.getAlpha() > 0) totalHeight += layout.getHeight();
            return totalHeight;
        }
        
   private LinearLayout createEventLayout(Activity activity, boolean isOn, String functionName) {
            LinearLayout eventLayout = new LinearLayout(activity);
            eventLayout.setOrientation(LinearLayout.HORIZONTAL);
            eventLayout.setGravity(Gravity.CENTER_VERTICAL);
            eventLayout.setPadding(dpToPx(EVENT_PADDING_DP), dpToPx(EVENT_VERTICAL_PADDING_DP), 
                                 dpToPx(EVENT_PADDING_DP), dpToPx(EVENT_VERTICAL_PADDING_DP));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            eventLayout.setLayoutParams(params);
            
            ImageView imageView = new ImageView(activity);
            imageView.setLayoutParams(new LinearLayout.LayoutParams(dpToPx(MERGED_IMAGE_SIZE_DP), dpToPx(MERGED_IMAGE_SIZE_DP)));
            Bitmap toggleBitmap = createToggleBitmap(isOn, COLOR_DRAG_AREA);
            if (toggleBitmap != null) imageView.setImageBitmap(toggleBitmap);
            eventLayout.addView(imageView);
            
            LinearLayout textContainer = new LinearLayout(activity);
            textContainer.setOrientation(LinearLayout.VERTICAL);
            textContainer.setGravity(Gravity.CENTER_VERTICAL);
            textContainer.setPadding(dpToPx(TEXT_CONTAINER_PADDING_DP), dpToPx(TEXT_CONTAINER_VERTICAL_PADDING_DP), 
                                   dpToPx(TEXT_CONTAINER_PADDING_DP), dpToPx(TEXT_CONTAINER_VERTICAL_PADDING_DP));
            
            TextView titleText = new TextView(activity);
            titleText.setText("Module Toggled");
            titleText.setTextColor(Color.WHITE);
            titleText.setTextSize(16);
            titleText.setPadding(0, 0, 0, dpToPx(TEXT_ITEM_SPACING_DP));
            titleText.setGravity(Gravity.START);
            textContainer.addView(titleText);
            
            TextView statusText = new TextView(activity);
        statusText.setTextSize(14);
        statusText.setGravity(Gravity.START);
        String baseText = functionName + " has been "; // 使用传入的功能名称
        String statusWord = isOn ? "enabled" : "disabled";
        String fullText = baseText + statusWord;
        SpannableString spannable = new SpannableString(fullText);
        spannable.setSpan(new ForegroundColorSpan(Color.WHITE), 0, baseText.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        int statusColor = isOn ? Color.GREEN : Color.RED;
        spannable.setSpan(new ForegroundColorSpan(statusColor), baseText.length(), fullText.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        statusText.setText(spannable);
            textContainer.addView(statusText);
            
            eventLayout.addView(textContainer);
            return eventLayout;
        }
    }

    private static TextView createTextView(Activity activity, String text, int color, int padding) {
        TextView textView = new TextView(activity);
        textView.setText(text);
        textView.setTextColor(color);
        textView.setTextSize(16);
        textView.setPadding(padding, 0, padding, 0);
        return textView;
    }

    private static View createDivider(Activity activity, int margin) {
        View divider = new View(activity);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dpToPx(2), ViewGroup.LayoutParams.MATCH_PARENT);
        params.setMargins(0, 0, margin, 0);
        divider.setLayoutParams(params);
        divider.setBackgroundColor(Color.argb(150, 255, 255, 255));
        return divider;
    }

  // 在 DynamicIsland 类中添加以下方法
public static void setImageBitmap(Bitmap bitmap) {
    if (currentActivity == null || currentActivity.isFinishing()) {
        return;
    }
    
    currentActivity.runOnUiThread(new Runnable() {
        @Override
        public void run() {
            if (container != null) {
                // 查找并更新图片视图
                LinearLayout imageContainer = (LinearLayout) container.getChildAt(0);
                if (imageContainer != null && imageContainer.getChildCount() > 0) {
                    ImageView imageView = (ImageView) imageContainer.getChildAt(0);
                    if (imageView != null && bitmap != null) {
                        imageView.setImageBitmap(bitmap);
                        imageView.setColorFilter(COLOR_DRAG_AREA, PorterDuff.Mode.SRC_IN);
                    }
                }
            }
        }
    });
}

// 修改 loadImageFromAssets 方法，优先使用传入的Bitmap
private static Bitmap loadImageFromAssets(Activity activity, String assetPath) {
    // 如果有通过setImageBitmap设置的图片，直接使用
    if (imageBitmapCache != null) {
        return imageBitmapCache;
    }
    
    try {
        // 否则尝试从assets加载
        ClassLoader moduleClassLoader = DynamicIsland.class.getClassLoader();
        if (moduleClassLoader == null) return null;
        InputStream is = moduleClassLoader.getResourceAsStream("assets/" + assetPath);
        if (is != null) return BitmapFactory.decodeStream(is);
        return null;
    } catch (Exception e) { e.printStackTrace(); return null; }
}

// 添加静态变量缓存图片
private static Bitmap imageBitmapCache = null;

public static void setImageBitmapCache(Bitmap bitmap) {
    imageBitmapCache = bitmap;
}

    // dpToPx 转换方法
    private static int dpToPx(int dp) {
        if (currentActivity == null || currentActivity.isFinishing()) return dp;
        DisplayMetrics metrics = currentActivity.getResources().getDisplayMetrics();
        return (int) (dp * metrics.density + 0.5f);
    }

    private static int dpToPx(float dp) {
        if (currentActivity == null || currentActivity.isFinishing()) return (int) dp;
        DisplayMetrics metrics = currentActivity.getResources().getDisplayMetrics();
        return (int) (dp * metrics.density + 0.5f);
    }

   
    
    public static void cancelAllAnimations() {
        handler.post(() -> {
            eventQueue.clear();
            isProcessingQueue = false;
            isAnimating = false;
            if (currentDismissAnimator != null && currentDismissAnimator.isRunning()) {
                currentDismissAnimator.cancel();
                currentDismissAnimator = null;
            }
            if (currentMergedBox != null && currentMergedBox.currentAnimatorSet != null && currentMergedBox.currentAnimatorSet.isRunning()) currentMergedBox.currentAnimatorSet.cancel();
            if (animationContainer != null) {
                animationContainer.removeAllViews();
                animationContainer.setVisibility(View.GONE);
            }
            if (container != null) container.setVisibility(View.VISIBLE);
            currentMergedBox = null;
        });
    }

    public static void release() {
        handler.post(() -> {
            if (windowManager != null) {
                if (container != null && container.getParent() != null) {
                    windowManager.removeView(container);
                }
                if (animationContainer != null && animationContainer.getParent() != null) {
                    windowManager.removeView(animationContainer);
                }
            }
            cancelAllAnimations();
            currentActivity = null;
            windowManager = null;
        });
    }
  // ==================== 方块检测相关功能 ====================

// 显示或隐藏方块检测框
public static void showBlockDetectionBox(boolean show) {
    if (currentActivity == null || currentActivity.isFinishing()) {
        return;
    }
    
    currentActivity.runOnUiThread(new Runnable() {
        @Override
        public void run() {
            try {
                if (show) {
                    createBlockDetectionBox();
                    if (blockDetectionBox != null && blockDetectionBox.box != null) {
                        animationContainer.addView(blockDetectionBox.box);
                        container.setVisibility(View.GONE);
                        animationContainer.setVisibility(View.VISIBLE);
                        
                        // 启用硬件加速层
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.HONEYCOMB) {
                            blockDetectionBox.box.setLayerType(View.LAYER_TYPE_HARDWARE, null);
                            blockDetectionBox.box.buildLayer();
                        }
                        
                        blockDetectionBox.startAppearAnimation();
                    }
                } else {
                    if (blockDetectionBox != null && blockDetectionBox.box != null && 
                        blockDetectionBox.box.getParent() != null) {
                        blockDetectionBox.startDisappearAnimation();
                    }
                }
            } catch (Exception e) {
                Log.e("DynamicIsland", "showBlockDetectionBox error: " + e.getMessage());
            }
        }
    });
}

// 更新方块检测显示
public static void updateBlockDetectionDisplay(boolean isBlock, int blockCount, double blockRate) {
    if (currentActivity == null || currentActivity.isFinishing()) {
        return;
    }
    
    currentActivity.runOnUiThread(new Runnable() {
        @Override
        public void run() {
            try {
                if (blockDetectionBox != null && blockDetectionBox.box != null) {
                    blockDetectionBox.updateDisplay(isBlock, blockCount, blockRate);
                }
            } catch (Exception e) {
                Log.e("DynamicIsland", "updateBlockDetectionDisplay error: " + e.getMessage());
            }
        }
    });
}

// 方块检测框实例
private static BlockDetectionBox blockDetectionBox;

// 创建方块检测框
private static void createBlockDetectionBox() {
    try {
        if (blockDetectionBox != null && blockDetectionBox.box != null && 
            blockDetectionBox.box.getParent() != null) {
            animationContainer.removeView(blockDetectionBox.box);
        }
        blockDetectionBox = new BlockDetectionBox(currentActivity);
        
        if (blockDetectionBox.box != null) {
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, 
                ViewGroup.LayoutParams.WRAP_CONTENT
            );
            params.topMargin = dpToPx(CONTAINER_MARGIN_TOP_DP);
            params.gravity = Gravity.CENTER_HORIZONTAL;
            blockDetectionBox.box.setLayoutParams(params);
        }
    } catch (Exception e) {
        Log.e("DynamicIsland", "createBlockDetectionBox error: " + e.getMessage());
    }
}

// 方块检测框内部类 - 包含圆角进度条
private static class BlockDetectionBox {
    LinearLayout box;
    TextView titleTextView;
    TextView blocksLeftTextView;
    View progressBarBackground;
    View progressBarForeground;
    int maxBlocks = 64; // 最大方块数量
    int currentBlockCount = 0; // 当前方块数量
    ValueAnimator currentProgressAnimator; // 当前进度条动画
    
    // 优化后的插值器 - 换回 AccelerateDecelerateInterpolator 保持流畅度
    Interpolator progressInterpolator = new AccelerateDecelerateInterpolator(); // 换回经典插值器
    // 快速弹性插值器 - 用于大幅度变化
    Interpolator bounceInterpolator = new OvershootInterpolator(1.5f); // 稍微降低张力，减少计算
    
    // 用于跟踪硬件加速状态的成员变量
    private boolean hardwareAcceleratedForAnimation = false;
    
    BlockDetectionBox(Activity activity) {
        try {
            this.box = createBox(activity);
            if (this.box != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.HONEYCOMB) {
                // 为整个box启用硬件加速
                this.box.setLayerType(View.LAYER_TYPE_HARDWARE, null);
            }
        } catch (Exception e) {
            Log.e("DynamicIsland", "BlockDetectionBox constructor error: " + e.getMessage());
            this.box = null;
        }
    }
    
    private LinearLayout createBox(Activity activity) {
        try {
            // 创建主框体，使用与Module Toggle动画框相同的样式
            LinearLayout box = new LinearLayout(activity);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER_VERTICAL);
            
            // 启用硬件加速
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.HONEYCOMB) {
                box.setLayerType(View.LAYER_TYPE_HARDWARE, null);
                box.setTranslationZ(dpToPx(1)); // 轻微提升Z轴，确保硬件加速生效
            }
            
            // 主框体背景 - 使用GradientDrawable
            GradientDrawable mainBackground = new GradientDrawable();
            mainBackground.setColor(Color.argb(100, 0, 0, 0));
            mainBackground.setCornerRadius(dpToPx(ANIMATION_CORNER_RADIUS_DP));
            box.setBackground(mainBackground);
            
            // 增加动画框与内容物内边距3dp
            int extraContentPadding = 3;
            box.setPadding(
                dpToPx(PADDING_DP + extraContentPadding), 
                dpToPx(PADDING_DP + extraContentPadding - 2), // 上内边距调整
                dpToPx(PADDING_DP + extraContentPadding), 
                dpToPx(PADDING_DP + extraContentPadding - 1)  // 下内边距调整
            );
            
            // 创建内容容器（水平布局）
            LinearLayout contentContainer = new LinearLayout(activity);
            contentContainer.setOrientation(LinearLayout.HORIZONTAL);
            contentContainer.setGravity(Gravity.CENTER_VERTICAL);
            
            // 创建图标容器
            FrameLayout iconContainer = new FrameLayout(activity);
            LinearLayout.LayoutParams iconContainerParams = new LinearLayout.LayoutParams(
                dpToPx(MERGED_IMAGE_SIZE_DP), dpToPx(MERGED_IMAGE_SIZE_DP)
            );
            iconContainerParams.setMargins(0, 0, dpToPx(6), 0); // 增加图标和文字的间距
            iconContainer.setLayoutParams(iconContainerParams);
            
            // 创建背景层
            View backgroundView = new View(activity);
            int backgroundSize = dpToPx(MERGED_IMAGE_SIZE_DP);
            FrameLayout.LayoutParams bgParams = new FrameLayout.LayoutParams(
                backgroundSize, backgroundSize
            );
            bgParams.gravity = Gravity.CENTER;
            backgroundView.setLayoutParams(bgParams);
            
            GradientDrawable bgDrawable = new GradientDrawable();
            bgDrawable.setShape(GradientDrawable.RECTANGLE);
            bgDrawable.setColor(0xFF98503F);
            bgDrawable.setAlpha(128);
            bgDrawable.setCornerRadius(dpToPx(10f));
            backgroundView.setBackground(bgDrawable);
            
            iconContainer.addView(backgroundView);
            
            // 创建图标
            ImageView iconImageView = new ImageView(activity);
            int iconSize = dpToPx(MERGED_IMAGE_SIZE_DP * 0.65f);
            FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(
                iconSize, iconSize
            );
            iconParams.gravity = Gravity.CENTER;
            iconImageView.setLayoutParams(iconParams);
            
            // 加载cube.png图标
            Bitmap cubeBitmap = loadImageFromAssets(activity, "png/cube.png");
            if (cubeBitmap != null) {
                iconImageView.setImageBitmap(cubeBitmap);
                iconImageView.setAlpha(0.6f);
                iconImageView.setColorFilter(0xFFF2BCA7, PorterDuff.Mode.SRC_IN);
            }
            iconContainer.addView(iconImageView);
            
            contentContainer.addView(iconContainer);
            
            // 创建文本容器
            LinearLayout textContainer = new LinearLayout(activity);
            textContainer.setOrientation(LinearLayout.VERTICAL);
            textContainer.setGravity(Gravity.CENTER_VERTICAL);
            textContainer.setPadding(
                dpToPx(TEXT_CONTAINER_PADDING_DP), 
                dpToPx(TEXT_CONTAINER_VERTICAL_PADDING_DP - 2), // 减少上内边距
                dpToPx(TEXT_CONTAINER_PADDING_DP), 
                dpToPx(TEXT_CONTAINER_VERTICAL_PADDING_DP - 1)  // 减少下内边距
            );
            
            // 标题文本
            titleTextView = new TextView(activity);
            titleTextView.setText("Scaffold Toggled");
            titleTextView.setTextColor(0xFFF2BCA7);
            titleTextView.setTextSize(15);
            titleTextView.setAlpha(0.8f);
            FontManager.setFont(titleTextView,"fonts/Tahoma.ttf");
            titleTextView.setPadding(0, 0, 0, dpToPx(-4)); // 减少标题和剩余块数的间距
            titleTextView.setGravity(Gravity.START);
            textContainer.addView(titleTextView);
            
            // 剩余块数文本
            blocksLeftTextView = new TextView(activity);
            blocksLeftTextView.setText("-- blocks left - 0.0 block/s");
            blocksLeftTextView.setTextColor(Color.WHITE);
            blocksLeftTextView.setTextSize(10);
            FontManager.setFont(blocksLeftTextView,"fonts/Tahoma.ttf");
            blocksLeftTextView.setGravity(Gravity.START);
            blocksLeftTextView.setPadding(0, 0, 0, 0); // 减少文本和进度条的间距
            textContainer.addView(blocksLeftTextView);
            
            contentContainer.addView(textContainer);
            box.addView(contentContainer);
            
            // 创建进度条容器 - 调整宽度和位置
            LinearLayout progressBarContainer = new LinearLayout(activity);
            progressBarContainer.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                dpToPx(176), // 减少2dp，给左右各留出2dp的边距
                dpToPx(10)   // 高度10dp
            );
            progressParams.setMargins(dpToPx(2 + extraContentPadding), dpToPx(4), dpToPx(2 + extraContentPadding), 0); // 考虑额外内边距
            progressParams.gravity = Gravity.CENTER_HORIZONTAL; // 水平居中
            progressBarContainer.setLayoutParams(progressParams);
            
            // 创建进度条背景（完全圆角）
            progressBarBackground = new View(activity);
            LinearLayout.LayoutParams bgBarParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dpToPx(10) // 高度10dp
            );
            progressBarBackground.setLayoutParams(bgBarParams);
            
            GradientDrawable progressBgDrawable = new GradientDrawable();
            progressBgDrawable.setShape(GradientDrawable.RECTANGLE);
            progressBgDrawable.setColor(0xFF241B18);
                progressBgDrawable.setAlpha(200);
            progressBgDrawable.setCornerRadius(dpToPx(5)); // 完全圆角，半径设为高度的一半
            progressBarBackground.setBackground(progressBgDrawable);
            
            // 为进度条背景启用硬件加速
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.HONEYCOMB) {
                progressBarBackground.setLayerType(View.LAYER_TYPE_HARDWARE, null);
            }
            
            // 创建进度条前景（完全圆角）
            progressBarForeground = new View(activity);
            FrameLayout.LayoutParams fgBarParams = new FrameLayout.LayoutParams(
                0, // 初始宽度为0
                dpToPx(10) // 高度10dp
            );
            fgBarParams.gravity = Gravity.START; // 从左开始
            progressBarForeground.setLayoutParams(fgBarParams);
            
            // 创建简单圆角进度条前景
            GradientDrawable progressFgDrawable = new GradientDrawable();
            progressFgDrawable.setShape(GradientDrawable.RECTANGLE);
            progressFgDrawable.setColor(0xFFF2BCA7); // 简单的单色
            progressFgDrawable.setAlpha(150);
            progressFgDrawable.setCornerRadius(dpToPx(5)); // 完全圆角，半径设为高度的一半
            
            progressBarForeground.setBackground(progressFgDrawable);
            
            // 为进度条前景启用硬件加速（重要！）
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.HONEYCOMB) {
                progressBarForeground.setLayerType(View.LAYER_TYPE_HARDWARE, null);
                progressBarForeground.setTranslationZ(dpToPx(2)); // 更高的Z轴确保在上层渲染
            }
            
            // 创建进度条容器（FrameLayout）
            FrameLayout progressFrame = new FrameLayout(activity);
            LinearLayout.LayoutParams frameParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dpToPx(10)
            );
            progressFrame.setLayoutParams(frameParams);
            progressFrame.addView(progressBarBackground);
            progressFrame.addView(progressBarForeground);
            
            // 为整个进度条容器启用硬件加速
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.HONEYCOMB) {
                progressFrame.setLayerType(View.LAYER_TYPE_HARDWARE, null);
            }
            
            progressBarContainer.addView(progressFrame);
            box.addView(progressBarContainer);
            
            // 初始设置为透明
            box.setAlpha(0f);
            
            return box;
        } catch (Exception e) {
            Log.e("DynamicIsland", "createBox error: " + e.getMessage());
            return null;
        }
    }
    
    void updateDisplay(boolean isBlock, int blockCount, double blockRate) {
        try {
            if (blocksLeftTextView == null || box == null) {
                return;
            }
            
            // 格式化速率显示
            String rateText;
            if (blockRate < 0.1) {
                rateText = "0.0";
            } else {
                rateText = String.format("%.1f", blockRate);
            }
            
            // 更新剩余块数显示
            String blocksLeftText = blockCount + " blocks left - " + rateText + " block/s";
            blocksLeftTextView.setText(blocksLeftText);
            
            // 更新进度条
            updateProgressBar(blockCount);
        } catch (Exception e) {
            Log.e("DynamicIsland", "updateDisplay error: " + e.getMessage());
        }
    }
    
    private void updateProgressBar(final int blockCount) {
        try {
            if (progressBarForeground == null || progressBarBackground == null || box == null) {
                return;
            }
            
            // 记录当前方块数量
            final int previousBlockCount = currentBlockCount; // 改为final
            currentBlockCount = blockCount;
            
            // 计算进度百分比（0-1），限制最大值为1
            final float progress = Math.min(1.0f, Math.max(0f, (float) blockCount / maxBlocks));
            
            // 在主线程执行
            box.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        // 获取背景宽度
                        int backgroundWidth = progressBarBackground.getWidth();
                        if (backgroundWidth <= 0) {
                            // 使用固定宽度176dp（已经减去了2dp边距）
                            backgroundWidth = dpToPx(176);
                        }
                        
                        // 计算目标宽度
                        final int targetWidth = (int) (backgroundWidth * progress);
                        
                        // 获取当前宽度
                        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) progressBarForeground.getLayoutParams();
                        final int currentWidth = params.width;
                        
                        // 如果宽度相同，无需动画
                        if (currentWidth == targetWidth) {
                            return;
                        }
                        
                        // 取消之前的动画
                        if (currentProgressAnimator != null && currentProgressAnimator.isRunning()) {
                            currentProgressAnimator.cancel();
                            currentProgressAnimator = null;
                        }
                        
                        // 计算变化大小
                        int change = Math.abs(targetWidth - currentWidth);
                        final float percentageChange = change / (float) backgroundWidth;
                        
                        // 计算方块数量的实际变化
                        int blockChange = Math.abs(blockCount - previousBlockCount);
                        
                        // 判断是否为大幅度变化（超过8个方块的变化）
                        final boolean isLargeChange = blockChange > 8;
                        
                        // 优化动画参数 - 针对小幅度变化优化
                        long duration;
                        Interpolator interpolator;
                        float bounceStrength;
                        
                        if (isLargeChange) {
                            // 大幅度变化：使用快速弹性动画
                            duration = 220; // 较短但足够展示弹性效果
                            interpolator = bounceInterpolator;
                            bounceStrength = 0.12f; // 适中的弹性效果
                        } else {
                            // 小幅度变化：使用原有的AccelerateDecelerateInterpolator保持流畅度
                            // 根据变化比例计算动画时长，更平滑的过渡
                            if (percentageChange < 0.05f) {
                                duration = 120; // 非常小的变化，快速完成
                            } else if (percentageChange < 0.15f) {
                                duration = 160; // 较小变化
                            } else if (percentageChange < 0.3f) {
                                duration = 200; // 中等变化
                            } else {
                                duration = 280; // 较大变化，但依然不是大幅度
                            }
                            interpolator = progressInterpolator; // 使用AccelerateDecelerateInterpolator
                            bounceStrength = 0f; // 小幅度变化不添加弹性，减少计算量
                        }
                        
                        // 简化硬件加速设置 - 避免频繁的层类型切换
                        // 使用成员变量跟踪硬件加速状态
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.HONEYCOMB) {
                            // 检查当前是否已经有硬件加速层
                            int currentLayerType = progressBarForeground.getLayerType();
                            if (currentLayerType != View.LAYER_TYPE_HARDWARE) {
                                // 只在需要时启用硬件加速
                                if (isLargeChange || percentageChange > 0.2f) {
                                    progressBarForeground.setLayerType(View.LAYER_TYPE_HARDWARE, null);
                                    hardwareAcceleratedForAnimation = true;
                                } else {
                                    hardwareAcceleratedForAnimation = false;
                                }
                            } else {
                                hardwareAcceleratedForAnimation = true;
                            }
                        } else {
                            hardwareAcceleratedForAnimation = false;
                        }
                        
                        // 重置缩放，确保从正确状态开始
                        progressBarForeground.setScaleY(1.0f);
                        
                        // 保存当前状态用于内部类
                        final float finalBounceStrength = bounceStrength;
                        final Interpolator finalInterpolator = interpolator;
                        final long finalDuration = duration;
                        
                        // 创建平滑宽度动画
                        currentProgressAnimator = ValueAnimator.ofInt(currentWidth, targetWidth);
                        currentProgressAnimator.setDuration(finalDuration);
                        currentProgressAnimator.setInterpolator(finalInterpolator);
                        
                        currentProgressAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                            @Override
                            public void onAnimationUpdate(ValueAnimator animation) {
                                try {
                                    int width = (int) animation.getAnimatedValue();
                                    FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) progressBarForeground.getLayoutParams();
                                    p.width = width;
                                    progressBarForeground.setLayoutParams(p);
                                    
                                    // 根据变化幅度应用不同的效果
                                    float fraction = animation.getAnimatedFraction();
                                    if (isLargeChange && fraction < 0.9f) {
                                        // 大幅度变化：弹性效果
                                        float bounceEffect = finalBounceStrength * (float) Math.sin(fraction * Math.PI * 2);
                                        progressBarForeground.setScaleY(1.0f + bounceEffect);
                                    }
                                    // 小幅度变化：不添加弹性效果，减少计算量，提升流畅度
                                    
                                } catch (Exception e) {
                                    Log.e("DynamicIsland", "progress bar animation error: " + e.getMessage());
                                }
                            }
                        });
                        
                        currentProgressAnimator.addListener(new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationStart(Animator animation) {
                                // 动画开始时确保视图可见
                                progressBarForeground.setVisibility(View.VISIBLE);
                            }
                            
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                try {
                                    // 动画结束时确保没有变形，恢复原始状态
                                    progressBarForeground.setScaleY(1.0f);
                                    currentProgressAnimator = null;
                                    
                                    // 清理硬件加速层 - 只在必要时延迟清理
                                    if (hardwareAcceleratedForAnimation && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.HONEYCOMB) {
                                        // 延迟清理，避免频繁切换层类型
                                        progressBarForeground.postDelayed(new Runnable() {
                                            @Override
                                            public void run() {
                                                if (progressBarForeground != null && currentProgressAnimator == null) {
                                                    // 只在没有动画运行时清理
                                                    progressBarForeground.setLayerType(View.LAYER_TYPE_NONE, null);
                                                }
                                            }
                                        }, 300);
                                    }
                                    
                                } catch (Exception e) {
                                    Log.e("DynamicIsland", "progress animation end error: " + e.getMessage());
                                }
                            }
                            
                            @Override
                            public void onAnimationCancel(Animator animation) {
                                currentProgressAnimator = null;
                                progressBarForeground.setScaleY(1.0f);
                                
                                // 取消时也清理硬件加速
                                if (hardwareAcceleratedForAnimation && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.HONEYCOMB) {
                                    progressBarForeground.post(new Runnable() {
                                        @Override
                                        public void run() {
                                            if (progressBarForeground != null) {
                                                progressBarForeground.setLayerType(View.LAYER_TYPE_NONE, null);
                                            }
                                        }
                                    });
                                }
                            }
                        });
                        
                        // 开始动画
                        currentProgressAnimator.start();
                        
                    } catch (Exception e) {
                        Log.e("DynamicIsland", "updateProgressBar UI error: " + e.getMessage());
                    }
                }
            });
        } catch (Exception e) {
            Log.e("DynamicIsland", "updateProgressBar error: " + e.getMessage());
        }
    }
    
    void startAppearAnimation() {
        if (box == null) return;
        
        try {
            // 初始设置进度条宽度为0
            if (progressBarForeground != null) {
                FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) progressBarForeground.getLayoutParams();
                params.width = 0;
                progressBarForeground.setLayoutParams(params);
                progressBarForeground.setVisibility(View.VISIBLE);
            }
            
            // 为出现动画启用硬件加速
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.HONEYCOMB) {
                box.setLayerType(View.LAYER_TYPE_HARDWARE, null);
                box.buildLayer();
            }
            
            // 换回 AccelerateDecelerateInterpolator 保持流畅度
            Interpolator appearInterpolator = new AccelerateDecelerateInterpolator(); // 换回经典插值器
            
            ValueAnimator alphaAnim = ValueAnimator.ofFloat(0f, 1f);
            alphaAnim.setDuration(ANIMATION_DURATION);
            alphaAnim.setInterpolator(appearInterpolator);
            
            alphaAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    try {
                        float alpha = (float) animation.getAnimatedValue();
                        box.setAlpha(alpha);
                        
                        // 简化缩放效果，减少计算
                        float scale = 0.95f + 0.05f * alpha; // 恢复原有的缩放比例
                        box.setScaleX(scale);
                        box.setScaleY(scale);
                        
                    } catch (Exception e) {
                        Log.e("DynamicIsland", "appear animation error: " + e.getMessage());
                    }
                }
            });
            
            alphaAnim.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    if (box != null) {
                        box.setScaleX(1.0f);
                        box.setScaleY(1.0f);
                    }
                }
            });
            
            // 初始显示
            if (blocksLeftTextView != null) {
                blocksLeftTextView.setText("-- blocks left - 0.0 block/s");
            }
            alphaAnim.start();
        } catch (Exception e) {
            Log.e("DynamicIsland", "startAppearAnimation error: " + e.getMessage());
        }
    }
    
    void startDisappearAnimation() {
        if (box == null) return;
        
        try {
            // 为消失动画启用硬件加速
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.HONEYCOMB) {
                box.setLayerType(View.LAYER_TYPE_HARDWARE, null);
                box.buildLayer();
            }
            
            // 换回 AccelerateInterpolator 保持流畅度
            Interpolator disappearInterpolator = new AccelerateInterpolator(); // 换回经典插值器
            
            ValueAnimator alphaAnim = ValueAnimator.ofFloat(1f, 0f);
            alphaAnim.setDuration(ANIMATION_DURATION);
            alphaAnim.setInterpolator(disappearInterpolator);
            
            alphaAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    try {
                        float alpha = (float) animation.getAnimatedValue();
                        box.setAlpha(alpha);
                        
                    } catch (Exception e) {
                        Log.e("DynamicIsland", "disappear animation error: " + e.getMessage());
                    }
                }
            });
            
            alphaAnim.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    try {
                        if (box.getParent() != null) {
                            animationContainer.removeView(box);
                        }
                        
                        // 恢复主容器显示
                        if (animationContainer.getChildCount() == 0) {
                            animationContainer.setVisibility(View.GONE);
                            if (container != null) {
                                container.setVisibility(View.VISIBLE);
                            }
                        }
                        
                        blockDetectionBox = null;
                    } catch (Exception e) {
                        Log.e("DynamicIsland", "disappear animation end error: " + e.getMessage());
                    }
                }
                
                @Override
                public void onAnimationCancel(Animator animation) {
                    // 清理
                    blockDetectionBox = null;
                }
            });
            
            alphaAnim.start();
        } catch (Exception e) {
            Log.e("DynamicIsland", "startDisappearAnimation error: " + e.getMessage());
        }
    }
}
}