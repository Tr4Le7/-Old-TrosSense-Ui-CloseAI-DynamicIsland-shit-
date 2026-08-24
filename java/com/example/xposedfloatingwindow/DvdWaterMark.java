package com.example.xposedfloatingwindow;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Rect;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.shape.CornerFamily;
import com.google.android.material.shape.MaterialShapeDrawable;
import com.google.android.material.shape.ShapeAppearanceModel;

public class DvdWaterMark implements FunctionModule {

    private static final int COLOR_TRACK_DEFAULT = 0xFF444444;
    private static final int COLOR_TRACK_ACTIVE = 0xFFF2BCA7;
    private static final int SLIDER_CONTAINER_HEIGHT = 60;
    private static final int COLOR_TEXT_WHITE = Color.rgb(245, 245, 245);

    private final Activity activity;
    private int currentAlpha = 64;
    private int currentSize = 0;
    private Keybind1 keybind1;
    private ValueAnimator scaleAnimator;

    private interface ValueUpdateListener {
        void onValueUpdate(int value);
    }

    public DvdWaterMark(Activity activity) {
        this.activity = activity;
        this.currentAlpha = 64;
        this.currentSize = 0;

        FunctionState.registerListener(new FunctionState.FunctionStateListener() {
            @Override
            public void onFunctionStateChanged(String functionName, boolean enabled) {
                if (FunctionState.FUNCTION_DVD_WATERMARK.equals(functionName)) {
                    if (keybind1 != null) {
                        keybind1.syncButtonState(enabled);
                    }
                }
            }
        });
    }

    @Override
    public String getFunctionName() {
        return "DvdWaterMark";
    }

    @Override
    public View createExpandPanel(Context context, ViewGroup parent) {
        // 确保 parent 是 LinearLayout，如果不是则创建一个新的
        LinearLayout expandPanel;
        if (parent instanceof LinearLayout) {
            expandPanel = (LinearLayout) parent;
        } else {
            expandPanel = new LinearLayout(activity);
            expandPanel.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        
        expandPanel.removeAllViews();
        expandPanel.setOrientation(LinearLayout.VERTICAL);

        // Keybind1 开关
        keybind1 = Keybind1.addKeybindSwitch(activity, expandPanel, null);

        // 透明度滑块布局
        LinearLayout alphaLayout = createAlphaLayout();
        expandPanel.addView(alphaLayout);

        FrameLayout alphaSliderContainer = createAlphaSliderContainer();
        expandPanel.addView(alphaSliderContainer);

        alphaSliderContainer.post(() -> {
            int width = alphaSliderContainer.getWidth();
            initSliderPosition(alphaSliderContainer, currentAlpha, 64, 256, width);
        });

        // 大小滑块布局
        LinearLayout sizeLayout = createSizeLayout();
        expandPanel.addView(sizeLayout);

        FrameLayout sizeSliderContainer = createSizeSliderContainer();
        expandPanel.addView(sizeSliderContainer);

        sizeSliderContainer.post(() -> {
            int width = sizeSliderContainer.getWidth();
            initSliderPosition(sizeSliderContainer, currentSize, 0, 100, width);
        });

        // 文本输入布局
        LinearLayout textLayout = createTextLayout();
        expandPanel.addView(textLayout);

        // 设置滑块监听
        setupSliderTouchListener(
            alphaSliderContainer,
            alphaSliderContainer.getChildAt(2), // thumb
            alphaSliderContainer.getChildAt(1), // foregroundTrack
            currentAlpha, 64, 256,
            value -> {
                currentAlpha = value;
                Function1.setWatermarkAlpha(value);
            }
        );

        setupSliderTouchListener(
            sizeSliderContainer,
            sizeSliderContainer.getChildAt(2), // thumb
            sizeSliderContainer.getChildAt(1), // foregroundTrack
            currentSize, 0, 100,
            value -> {
                currentSize = value;
                Function1.setWatermarkTextSize(value);
            }
        );

        return expandPanel;
    }

    @Override
    public void onStateChanged(boolean enabled) {
        FunctionState.setFunctionState(FunctionState.FUNCTION_DVD_WATERMARK, enabled);
        if (enabled) {
            Function1.enable();
            DynamicIsland.showWatermarkAnimation(true, "DvdWaterMark");
        } else {
            Function1.disable();
            DynamicIsland.showWatermarkAnimation(false, "DvdWaterMark");
        }
        if (keybind1 != null) {
            keybind1.syncButtonState(enabled);
        }
    }

    // -------------------- 私有辅助方法 --------------------

    private LinearLayout createAlphaLayout() {
        LinearLayout alphaLayout = new LinearLayout(activity);
        alphaLayout.setOrientation(LinearLayout.HORIZONTAL);
        alphaLayout.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        alphaLayout.setPadding(0, 0, 0, UIUtils.dpToPx(activity, 10) / 3);

        TextView alphaLabel = new TextView(activity);
        alphaLabel.setText("透明度:");
        alphaLabel.setTextColor(COLOR_TEXT_WHITE);
        alphaLabel.setTextSize(14);
        alphaLayout.addView(alphaLabel);

        final TextView alphaValue = new TextView(activity);
        alphaValue.setText(String.valueOf(currentAlpha));
        alphaValue.setTextColor(COLOR_TEXT_WHITE);
        alphaValue.setTextSize(14);
        alphaValue.setPadding(UIUtils.dpToPx(activity, 10) / 3, 0, 0, 0);
        alphaLayout.addView(alphaValue);

        return alphaLayout;
    }

    private FrameLayout createAlphaSliderContainer() {
        int sliderWidthPx = UIUtils.dpToPx(activity, 450) / 3;
        int sliderContainerHeightPx = UIUtils.dpToPx(activity, SLIDER_CONTAINER_HEIGHT) / 3;

        FrameLayout container = new FrameLayout(activity);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(sliderWidthPx, sliderContainerHeightPx);
        params.gravity = Gravity.CENTER_HORIZONTAL;
        container.setLayoutParams(params);
        container.setClipChildren(false);

        // 背景轨道
        FrameLayout bgTrack = createTrack(COLOR_TRACK_DEFAULT);
        FrameLayout.LayoutParams bgParams = new FrameLayout.LayoutParams(
                UIUtils.dpToPx(activity, 450) / 3,
                UIUtils.dpToPx(activity, 30) / 3);
        bgParams.gravity = Gravity.CENTER_VERTICAL;
        bgTrack.setLayoutParams(bgParams);
        container.addView(bgTrack);

        // 前景轨道
        FrameLayout fgTrack = createTrack(COLOR_TRACK_ACTIVE);
        FrameLayout.LayoutParams fgParams = new FrameLayout.LayoutParams(
                0,
                UIUtils.dpToPx(activity, 30) / 3);
        fgParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        fgTrack.setLayoutParams(fgParams);
        UiColorModule.applyForegroundTrackGradient(fgTrack);
        container.addView(fgTrack);

        // 滑块
        View thumb = createThumb();
        FrameLayout.LayoutParams thumbParams = new FrameLayout.LayoutParams(
                UIUtils.dpToPx(activity, 40) / 3,
                UIUtils.dpToPx(activity, 40) / 3);
        thumbParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        thumb.setLayoutParams(thumbParams);
        container.addView(thumb);

        return container;
    }

    private LinearLayout createSizeLayout() {
        LinearLayout sizeLayout = new LinearLayout(activity);
        sizeLayout.setOrientation(LinearLayout.HORIZONTAL);
        sizeLayout.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        sizeLayout.setPadding(0, UIUtils.dpToPx(activity, 20) / 3, 0, UIUtils.dpToPx(activity, 10) / 3);

        TextView sizeLabel = new TextView(activity);
        sizeLabel.setText("大小:");
        sizeLabel.setTextColor(COLOR_TEXT_WHITE);
        sizeLabel.setTextSize(14);
        sizeLayout.addView(sizeLabel);

        final TextView sizeValue = new TextView(activity);
        sizeValue.setText(String.valueOf(currentSize));
        sizeValue.setTextColor(COLOR_TEXT_WHITE);
        sizeValue.setTextSize(14);
        sizeValue.setPadding(UIUtils.dpToPx(activity, 10) / 3, 0, 0, 0);
        sizeLayout.addView(sizeValue);

        return sizeLayout;
    }

    private FrameLayout createSizeSliderContainer() {
        int sliderWidthPx = UIUtils.dpToPx(activity, 450) / 3;
        int sliderContainerHeightPx = UIUtils.dpToPx(activity, SLIDER_CONTAINER_HEIGHT) / 3;

        FrameLayout container = new FrameLayout(activity);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(sliderWidthPx, sliderContainerHeightPx);
        params.gravity = Gravity.CENTER_HORIZONTAL;
        container.setLayoutParams(params);

        FrameLayout bgTrack = createTrack(COLOR_TRACK_DEFAULT);
        FrameLayout.LayoutParams bgParams = new FrameLayout.LayoutParams(
                UIUtils.dpToPx(activity, 450) / 3,
                UIUtils.dpToPx(activity, 30) / 3);
        bgParams.gravity = Gravity.CENTER_VERTICAL;
        bgTrack.setLayoutParams(bgParams);
        container.addView(bgTrack);

        FrameLayout fgTrack = createTrack(COLOR_TRACK_ACTIVE);
        FrameLayout.LayoutParams fgParams = new FrameLayout.LayoutParams(
                0,
                UIUtils.dpToPx(activity, 30) / 3);
        fgParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        fgTrack.setLayoutParams(fgParams);
        UiColorModule.applyForegroundTrackGradient(fgTrack);
        container.addView(fgTrack);

        View thumb = createThumb();
        FrameLayout.LayoutParams thumbParams = new FrameLayout.LayoutParams(
                UIUtils.dpToPx(activity, 40) / 3,
                UIUtils.dpToPx(activity, 40) / 3);
        thumbParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        thumb.setLayoutParams(thumbParams);
        container.addView(thumb);

        return container;
    }

    private LinearLayout createTextLayout() {
        LinearLayout textLayout = new LinearLayout(activity);
        textLayout.setOrientation(LinearLayout.VERTICAL);
        textLayout.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        textLayout.setPadding(0, UIUtils.dpToPx(activity, 20) / 3, 0, UIUtils.dpToPx(activity, 10) / 3);

        TextView textLabel = new TextView(activity);
        textLabel.setText("文本:");
        textLabel.setTextColor(COLOR_TEXT_WHITE);
        textLabel.setTextSize(14);
        textLabel.setPadding(0, 0, 0, UIUtils.dpToPx(activity, 10) / 3);
        textLayout.addView(textLabel);

        LinearLayout inputRow = new LinearLayout(activity);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        inputRow.setGravity(Gravity.CENTER_VERTICAL);

        final EditText textInput = new EditText(activity);
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputParams.weight = 1;
        inputParams.rightMargin = UIUtils.dpToPx(activity, 10) / 3;
        textInput.setLayoutParams(inputParams);
        textInput.setText("B站Tr4Le7");
        textInput.setTextColor(COLOR_TEXT_WHITE);
        textInput.setTextSize(12);

        android.graphics.drawable.GradientDrawable bgDrawable = new android.graphics.drawable.GradientDrawable();
        bgDrawable.setColor(0xFF444444);
        bgDrawable.setCornerRadius(UIUtils.dpToPx(activity, 20) / 3);
        bgDrawable.setStroke(1, 0xFF666666);
        textInput.setBackground(bgDrawable);
        int inputPaddingPx = UIUtils.dpToPx(activity, 20) / 3;
        textInput.setPadding(inputPaddingPx, UIUtils.dpToPx(activity, 10) / 3, inputPaddingPx, UIUtils.dpToPx(activity, 10) / 3);
        textInput.setSingleLine(true);
        textInput.setCursorVisible(false);
        textInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        textInput.setInputType(InputType.TYPE_CLASS_TEXT);

        InputFilter[] filters = new InputFilter[1];
        filters[0] = new InputFilter.LengthFilter(10);
        textInput.setFilters(filters);

        inputRow.addView(textInput);
        textLayout.addView(inputRow);
        return textLayout;
    }

    private FrameLayout createTrack(int color) {
        FrameLayout track = new FrameLayout(activity);
        MaterialShapeDrawable drawable = new MaterialShapeDrawable();
        drawable.setFillColor(android.content.res.ColorStateList.valueOf(color));
        drawable.setShapeAppearanceModel(
                ShapeAppearanceModel.builder()
                        .setAllCorners(CornerFamily.ROUNDED, UIUtils.dpToPx(activity, 25) / 3)
                        .build());
        track.setBackground(drawable);
        return track;
    }

    private View createThumb() {
        View thumb = new View(activity);
        thumb.setBackgroundResource(android.R.drawable.presence_online);
        thumb.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
        thumb.setElevation(UIUtils.dpToPx(activity, 16) / 3);
        return thumb;
    }

    private void initSliderPosition(FrameLayout sliderContainer, int value, int min, int max, int containerWidth) {
        if (sliderContainer.getChildCount() < 3) return;
        
        View sliderThumb = sliderContainer.getChildAt(2);
        View foregroundTrack = sliderContainer.getChildAt(1);
        if (sliderThumb == null || foregroundTrack == null) return;

        value = Math.max(min, Math.min(max, value));

        float maxPosition = containerWidth - sliderThumb.getWidth();
        float position = (float) (value - min) / (max - min) * maxPosition;

        FrameLayout.LayoutParams thumbParams = (FrameLayout.LayoutParams) sliderThumb.getLayoutParams();
        thumbParams.leftMargin = (int) position;
        sliderThumb.setLayoutParams(thumbParams);

        FrameLayout.LayoutParams foregroundParams = (FrameLayout.LayoutParams) foregroundTrack.getLayoutParams();
        foregroundParams.width = (int) (position + sliderThumb.getWidth() / 2);
        foregroundTrack.setLayoutParams(foregroundParams);

        sliderThumb.requestLayout();
        foregroundTrack.requestLayout();
    }

    private void setupSliderTouchListener(final FrameLayout sliderContainer, final View sliderThumb,
                                          final View foregroundTrack, int initialValue,
                                          int minValue, int maxValue,
                                          final ValueUpdateListener listener) {
        final int minVal = minValue;
        final int maxVal = maxValue;
        final int[] currentValue = {initialValue};
        final float SCALE_NORMAL = 1.0f;
        final float SCALE_LARGE = 1.5f;
        final int[] thumbStartX = {0};
        final float[] touchStartX = {0};

        sliderContainer.setOnTouchListener(new View.OnTouchListener() {
            private boolean isThumbTouched = false;

            private void startScaleAnimation(float startScale, float endScale) {
                if (scaleAnimator != null && scaleAnimator.isRunning()) {
                    scaleAnimator.cancel();
                }
                scaleAnimator = ValueAnimator.ofFloat(startScale, endScale);
                scaleAnimator.setDuration(150);
                scaleAnimator.addUpdateListener(animation -> {
                    float scale = (float) animation.getAnimatedValue();
                    sliderThumb.setScaleX(scale);
                    sliderThumb.setScaleY(scale);
                });
                scaleAnimator.start();
            }

            private void updateSliderPosition(int value) {
                if (sliderContainer.getWidth() == 0) return;

                float maxPosition = sliderContainer.getWidth() - sliderThumb.getWidth();
                float position = (float) (value - minVal) / (maxVal - minVal) * maxPosition;

                FrameLayout.LayoutParams thumbParams = (FrameLayout.LayoutParams) sliderThumb.getLayoutParams();
                thumbParams.leftMargin = (int) position;
                sliderThumb.setLayoutParams(thumbParams);

                FrameLayout.LayoutParams foregroundParams = (FrameLayout.LayoutParams) foregroundTrack.getLayoutParams();
                foregroundParams.width = (int) (position + sliderThumb.getWidth() / 2);
                foregroundTrack.setLayoutParams(foregroundParams);

                sliderThumb.requestLayout();
                foregroundTrack.requestLayout();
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
                            thumbStartX[0] = sliderThumb.getLeft();
                            touchStartX[0] = event.getRawX();

                            startScaleAnimation(SCALE_NORMAL, SCALE_LARGE);
                            return true;
                        }
                        return false;

                    case MotionEvent.ACTION_MOVE:
                        if (isThumbTouched) {
                            float deltaX = event.getRawX() - touchStartX[0];
                            int newPosition = (int) (thumbStartX[0] + deltaX);
                            int maxPosition = sliderContainer.getWidth() - sliderThumb.getWidth();
                            newPosition = Math.min(maxPosition, Math.max(0, newPosition));

                            int newValue = (int) (minVal + ((float) newPosition / maxPosition * (maxVal - minVal)));
                            newValue = Math.max(minVal, Math.min(maxVal, newValue));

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
}