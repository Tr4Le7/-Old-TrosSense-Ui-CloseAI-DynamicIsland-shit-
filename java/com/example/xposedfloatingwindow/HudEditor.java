package com.example.xposedfloatingwindow;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.util.Log;
import android.view.ViewGroup;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.ScaleAnimation;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.animation.ValueAnimator;
import android.view.ViewOutlineProvider;
import android.graphics.Outline;

public class HudEditor {
    private Activity activity;
    private LinearLayout expandPanel;
    
    // 添加高度变化监听器接口
    public interface OnHeightChangeListener {
        void onHeightChanged();
    }
    
    private OnHeightChangeListener heightChangeListener;
    
    public void setOnHeightChangeListener(OnHeightChangeListener listener) {
        this.heightChangeListener = listener;
    }
    
    // 第一个颜色选择器
    private int currentColor = Color.WHITE;
    private float[] currentHSV = {210.0f, 0.4f, 1.0f}; // 柔和蓝色
    
    // 第二个颜色选择器
    private int currentColor2 = Color.rgb(255, 179, 229); // 柔和的粉色
    private float[] currentHSV2 = {330.0f, 0.3f, 1.0f}; // HSV for pink color
    
    // 颜色变化监听接口
    public interface ColorChangeListener {
        void onColorChanged(float hue, float saturation, float value, boolean isFirstColor);
    }
    
    // 原生渲染器颜色更新接口
    public interface NativeColorUpdateListener {
        void onColorsUpdated(float[] blueColorHSV, float[] pinkColorHSV);
    }
    
    private NativeColorUpdateListener nativeColorUpdateListener;

    // 颜色选择器状态
    private boolean isColorPickerExpanded = false;
    private boolean isColorPicker2Expanded = false;
    private LinearLayout fullColorPickerContainer;
    private LinearLayout fullColorPickerContainer2;
    private View colorPreview;
    private View colorPreview2;
    private HSVColorPicker hsvColorPicker;
    private HSVColorPicker hsvColorPicker2;
    private TextView hexCode;
    private TextView hexCode2;
    private FrameLayout hueSliderTrack;
    private FrameLayout hueSliderTrack2;
    private View hueSliderThumb;
    private View hueSliderThumb2;
    
    // ===== 新增：Outline 开关相关 =====
    private LinearLayout outlineRow1;
    private LinearLayout outlineRow2;
    private FrameLayout outlineSwitchTrack1;
    private FrameLayout outlineSwitchTrack2;
    private View outlineSwitchThumb1;
    private View outlineSwitchThumb2;
    private UiColorModule.TextureGradientView outlineGradientView1;
    private UiColorModule.TextureGradientView outlineGradientView2;
    private boolean outlineEnabled1 = false;
    private boolean outlineEnabled2 = false;
    
    private boolean currentEditingFirstColor = true; // 标记当前正在编辑哪个颜色

    // JNI方法声明
    private native void nativeUpdateGlobalColors(float[] blueHSV, float[] pinkHSV);
    private native float[] nativeGetBlueColor();
    private native float[] nativeGetPinkColor();
    
    // 加载本地库
    static {
        System.loadLibrary("libajarAI");
    }

    // HSV颜色选择器类 - 优化性能版本
    public class HSVColorPicker extends View {
        private Paint saturationValuePaint;
        private Paint indicatorPaint;
        private float currentHue = 0f;
        private float currentSaturation = 1f;
        private float currentValue = 1f;
        private ColorChangeListener colorChangeListener;
        private boolean isFirstColorPicker;
        private boolean isEnabled = true; // 添加启用状态
        
        // 添加缓存Bitmap
        private Bitmap saturationValueBitmap;
        private boolean needsBitmapUpdate = true;
        private int lastBitmapWidth = 0;
        private int lastBitmapHeight = 0;
        
        public HSVColorPicker(Context context) {
            super(context);
            init();
        }
        
        public HSVColorPicker(Context context, AttributeSet attrs) {
            super(context, attrs);
            init();
        }
        
        public HSVColorPicker(Context context, boolean isFirstColor) {
            super(context);
            this.isFirstColorPicker = isFirstColor;
            init();
        }
        
        private void init() {
            saturationValuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            saturationValuePaint.setStyle(Paint.Style.FILL);
            
            indicatorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            indicatorPaint.setColor(Color.WHITE);
            indicatorPaint.setStyle(Paint.Style.STROKE);
            indicatorPaint.setStrokeWidth(dpToPx(2));
            indicatorPaint.setShadowLayer(dpToPx(2), 0, 0, 0x80000000);
            
            // 启用硬件加速
            setLayerType(LAYER_TYPE_HARDWARE, null);
        }
        
        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            needsBitmapUpdate = true;
        }
        
        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            
            int width = getWidth();
            int height = getHeight();
            
            if (width == 0 || height == 0) return;
            
            // 使用Bitmap缓存来提高性能
            if (needsBitmapUpdate || saturationValueBitmap == null || 
                width != lastBitmapWidth || height != lastBitmapHeight) {
                updateSaturationValueBitmap(width, height);
                needsBitmapUpdate = false;
                lastBitmapWidth = width;
                lastBitmapHeight = height;
            }
            
            // 绘制缓存的Bitmap
            if (saturationValueBitmap != null) {
                canvas.drawBitmap(saturationValueBitmap, 0, 0, saturationValuePaint);
            }
            
            // 绘制指示器圆点
            float indicatorX = currentSaturation * width;
            float indicatorY = (1 - currentValue) * height;
            float indicatorRadius = dpToPx(6);
            canvas.drawCircle(indicatorX, indicatorY, indicatorRadius, indicatorPaint);
        }
        
        private void updateSaturationValueBitmap(int width, int height) {
            // 回收旧的Bitmap
            if (saturationValueBitmap != null) {
                saturationValueBitmap.recycle();
            }
            
            // 创建新的Bitmap
            saturationValueBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas bitmapCanvas = new Canvas(saturationValueBitmap);
            
            // 使用更高效的绘制方式 - 使用Shader而不是逐像素绘制
            for (int x = 0; x < width; x += 2) { // 每2像素采样一次，减少计算量
                float saturation = (float) x / width;
                
                // 创建垂直渐变的Paint
                Paint columnPaint = new Paint();
                int[] verticalColors = {
                    Color.HSVToColor(new float[]{currentHue, saturation, 1f}), // 顶部：Value=1
                    Color.HSVToColor(new float[]{currentHue, saturation, 0f})  // 底部：Value=0
                };
                LinearGradient gradient = new LinearGradient(
                    0, 0, 0, height, verticalColors, null, Shader.TileMode.CLAMP);
                columnPaint.setShader(gradient);
                
                // 绘制垂直列
                bitmapCanvas.drawRect(x, 0, x + 2, height, columnPaint);
            }
        }
        
        @Override
        public boolean onTouchEvent(MotionEvent event) {
            // 如果禁用，不处理触摸事件
            if (!isEnabled) {
                return false;
            }
            
            // 在触摸开始时请求父视图不拦截触摸事件，防止滑动冲突
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            
            int width = getWidth();
            int height = getHeight();
            
            float x = event.getX();
            float y = event.getY();
            
            // 限制在调色板范围内
            x = Math.max(0, Math.min(x, width));
            y = Math.max(0, Math.min(y, height));
            
            currentSaturation = x / width;
            currentValue = 1 - (y / height);
            
            // 限制在0-1范围内
            currentSaturation = Math.max(0, Math.min(1, currentSaturation));
            currentValue = Math.max(0, Math.min(1, currentValue));
            
            // 只在值改变时重绘
            invalidate();
            
            if (colorChangeListener != null) {
                colorChangeListener.onColorChanged(currentHue, currentSaturation, currentValue, isFirstColorPicker);
            }
            
            // 立即更新C++全局颜色
            updateNativeColorsImmediately();
            
            return true;
        }
        
        // 添加立即更新方法
        private void updateNativeColorsImmediately() {
            if (isFirstColorPicker) {
                float[] hsv = {currentHue, currentSaturation, currentValue};
                nativeUpdateGlobalColors(hsv, null);
                logColorUpdate("HSVColorPicker", hsv, true);
            } else {
                float[] hsv = {currentHue, currentSaturation, currentValue};
                nativeUpdateGlobalColors(null, hsv);
                logColorUpdate("HSVColorPicker", hsv, false);
            }
        }
        
        public void setEnabled(boolean enabled) {
            this.isEnabled = enabled;
        }
        
        public void setHue(float hue) {
            if (this.currentHue != hue) {
                this.currentHue = hue;
                needsBitmapUpdate = true;
                invalidate();
            }
        }
        
        public void setSaturationAndValue(float saturation, float value) {
            this.currentSaturation = saturation;
            this.currentValue = value;
            invalidate();
        }
        
        public void setColorChangeListener(ColorChangeListener listener) {
            this.colorChangeListener = listener;
        }
        
        public void setFirstColorPicker(boolean isFirst) {
            this.isFirstColorPicker = isFirst;
        }
        
        public float getCurrentHue() { return currentHue; }
        public float getCurrentSaturation() { return currentSaturation; }
        public float getCurrentValue() { return currentValue; }
        
        // 清理资源
        public void cleanup() {
            if (saturationValueBitmap != null) {
                saturationValueBitmap.recycle();
                saturationValueBitmap = null;
            }
        }
    }

    public HudEditor(Activity activity, LinearLayout expandPanel) {
        this.activity = activity;
        this.expandPanel = expandPanel;
        
        // 从C++获取初始颜色值
        initializeColorsFromNative();
        
        createColorPickers();
        setupColorPickerCallbacks();
        
        // 初始化完成后通知高度变化
        expandPanel.post(() -> {
            if (heightChangeListener != null) {
                heightChangeListener.onHeightChanged();
            }
        });
    }
    
    private void initializeColorsFromNative() {
        // 从C++获取初始颜色
        float[] nativeBlue = nativeGetBlueColor();
        float[] nativePink = nativeGetPinkColor();
        
        if (nativeBlue != null && nativeBlue.length == 3) {
            currentHSV = nativeBlue;
            currentColor = Color.HSVToColor(currentHSV);
            Log.d("HudEditor", "Loaded native blue: " + currentHSV[0] + ", " + currentHSV[1] + ", " + currentHSV[2]);
        }
        
        if (nativePink != null && nativePink.length == 3) {
            currentHSV2 = nativePink;
            currentColor2 = Color.HSVToColor(currentHSV2);
            Log.d("HudEditor", "Loaded native pink: " + currentHSV2[0] + ", " + currentHSV2[1] + ", " + currentHSV2[2]);
        }
    }

    public void setNativeColorUpdateListener(NativeColorUpdateListener listener) {
        this.nativeColorUpdateListener = new NativeColorUpdateListener() {
            @Override
            public void onColorsUpdated(float[] blueColorHSV, float[] pinkColorHSV) {
                // 同时通知Java层监听器和C++层
                if (listener != null) {
                    listener.onColorsUpdated(blueColorHSV, pinkColorHSV);
                }
                
                // 更新C++全局颜色
                if (blueColorHSV != null) {
                    nativeUpdateGlobalColors(blueColorHSV, null);
                }
                if (pinkColorHSV != null) {
                    nativeUpdateGlobalColors(null, pinkColorHSV);
                }
            }
        };
    }

    public void createColorPickers() {
        // 创建第一个颜色选择器
        createColorPicker("Primary Color", true);
        
        // 创建第二个颜色选择器
        createColorPicker("Secondary Color", false);
    }

    private void createColorPicker(String label, final boolean isFirstColor) {
        // Mark Color 行
        LinearLayout markColorLayout = new LinearLayout(activity);
        markColorLayout.setOrientation(LinearLayout.HORIZONTAL);
        markColorLayout.setLayoutParams(
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dpToPx(80) / 3));
        markColorLayout.setGravity(Gravity.CENTER_VERTICAL);
        markColorLayout.setPadding(0, 0, 0, dpToPx(10) / 3);

        TextView markColorLabel = new TextView(activity);
        markColorLabel.setText(label);
        markColorLabel.setTextColor(Color.rgb(245, 245, 245));
        markColorLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        markColorLabel.setLayoutParams(
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        FontManager.setFont(markColorLabel, "fonts/tenacity.ttf");
        markColorLayout.addView(markColorLabel);

        // 颜色预览块容器
        final FrameLayout colorPreviewClickArea = new FrameLayout(activity);
        int previewAreaWidth = dpToPx(90) / 3;
        int previewAreaHeight = dpToPx(50) / 3;
        LinearLayout.LayoutParams previewAreaParams =
                new LinearLayout.LayoutParams(previewAreaWidth, previewAreaHeight);
        colorPreviewClickArea.setLayoutParams(previewAreaParams);
        colorPreviewClickArea.setPadding(dpToPx(5) / 3, dpToPx(5) / 3, dpToPx(5) / 3, dpToPx(5) / 3);
        
        // 颜色预览块
        final View colorPreviewLocal = new View(activity);
        FrameLayout.LayoutParams previewParams =
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 
                        ViewGroup.LayoutParams.MATCH_PARENT);
        
        GradientDrawable previewBg = new GradientDrawable();
        if (isFirstColor) {
            previewBg.setColor(Color.HSVToColor(currentHSV));
        } else {
            previewBg.setColor(Color.HSVToColor(currentHSV2));
        }
        previewBg.setCornerRadius(dpToPx(8) / 3);
        colorPreviewLocal.setBackground(previewBg);
        colorPreviewLocal.setLayoutParams(previewParams);
        
        colorPreviewClickArea.addView(colorPreviewLocal);
        markColorLayout.addView(colorPreviewClickArea);
        expandPanel.addView(markColorLayout);

        // ===== 新增：添加 Outline 行（位于颜色行下方，颜色选择器上方）=====
        LinearLayout outlineRow = createOutlineRow(isFirstColor);
        expandPanel.addView(outlineRow);

        // 创建完整的颜色选择器
        createFullColorPicker(isFirstColor);

        // 保存引用
        if (isFirstColor) {
            colorPreview = colorPreviewLocal;
        } else {
            colorPreview2 = colorPreviewLocal;
        }

        // 颜色预览区域点击事件
        colorPreviewClickArea.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isFirstColor) {
                    // 第一个颜色选择器
                    if (isColorPickerExpanded) {
                        collapseFullColorPickerWithAnimation(true);
                        isColorPickerExpanded = false;
                    } else {
                        expandFullColorPickerWithAnimation(true);
                        isColorPickerExpanded = true;
                    }
                    currentEditingFirstColor = true;
                } else {
                    // 第二个颜色选择器
                    if (isColorPicker2Expanded) {
                        collapseFullColorPickerWithAnimation(false);
                        isColorPicker2Expanded = false;
                    } else {
                        expandFullColorPickerWithAnimation(false);
                        isColorPicker2Expanded = true;
                    }
                    currentEditingFirstColor = false;
                }
                
                // 更新触摸状态 - 允许两个颜色选择器同时响应触摸
                updateTouchEnabledStatesForBoth();
                
                // 通知外部高度变化
                if (heightChangeListener != null) {
                    expandPanel.postDelayed(() -> heightChangeListener.onHeightChanged(), 300);
                }
            }
        });
    }

    // ===== 新增：创建 Outline 开关行 =====
    private LinearLayout createOutlineRow(final boolean isFirstColor) {
        LinearLayout outlineRow = new LinearLayout(activity);
        outlineRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dpToPx(80) / 3);
        rowParams.setMargins(0, 0, 0, 0);
        outlineRow.setLayoutParams(rowParams);
        outlineRow.setGravity(Gravity.CENTER_VERTICAL);
        outlineRow.setPadding(0, 0, 0, dpToPx(10) / 3);

        // 左边文字
        TextView outlineLabel = new TextView(activity);
        outlineLabel.setText("Outline");
        outlineLabel.setTextColor(Color.rgb(245, 245, 245));
        outlineLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        outlineLabel.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        FontManager.setFont(outlineLabel, "fonts/tenacity.ttf");
        outlineRow.addView(outlineLabel);

        // 右边开关容器
        LinearLayout switchContainer = new LinearLayout(activity);
        switchContainer.setOrientation(LinearLayout.HORIZONTAL);
        switchContainer.setGravity(Gravity.CENTER_VERTICAL);

        // 轨道容器（包含背景、渐变层、滑块）
        final FrameLayout trackContainer = new FrameLayout(activity);
        trackContainer.setLayoutParams(new LinearLayout.LayoutParams(
                dpToPx(35) / 3,   // 宽 35dp
                dpToPx(15) / 3)); // 高 15dp
        trackContainer.setClipChildren(false);

        // 轨道背景（灰色）
        final FrameLayout switchTrack = new FrameLayout(activity);
        switchTrack.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        switchTrack.setBackgroundColor(0xFF444444); // 默认灰色
        switchTrack.setClipToOutline(true);
        switchTrack.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dpToPx(20) / 3);
            }
        });

        // 动态渐变层（使用 UiColorModule 的 TextureGradientView）
        final UiColorModule.TextureGradientView gradientView = 
                new UiColorModule.TextureGradientView(activity, UiColorModule.TYPE_SLIDER_TRACK_FG);
        gradientView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        gradientView.setAlpha(0f); // 初始隐藏
        gradientView.setClickable(false);
        gradientView.setFocusable(false);
        gradientView.setFocusableInTouchMode(false);
        gradientView.setOnTouchListener((v, event) -> false);
        gradientView.setClipToOutline(true);
        gradientView.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dpToPx(20) / 3);
            }
        });

        // 滑块（白色，尺寸 14dp）
        final View switchThumb = new View(activity);
        GradientDrawable thumbBg = new GradientDrawable();
        thumbBg.setCornerRadius(dpToPx(7) / 3);
        thumbBg.setColor(Color.WHITE);
        switchThumb.setBackground(thumbBg);
        switchThumb.setClipToOutline(true);
        switchThumb.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dpToPx(7) / 3);
            }
        });

        FrameLayout.LayoutParams thumbParams = new FrameLayout.LayoutParams(
                dpToPx(14) / 3,   // 宽 14dp
                dpToPx(14) / 3);  // 高 14dp
        thumbParams.gravity = Gravity.CENTER_VERTICAL;
        thumbParams.leftMargin = dpToPx(2) / 3; // 初始左边距（未激活）
        switchThumb.setLayoutParams(thumbParams);

        // 组装：背景在最下层，渐变层在上，滑块最上层
        trackContainer.addView(switchTrack);
        trackContainer.addView(gradientView);
        trackContainer.addView(switchThumb);

        switchContainer.addView(trackContainer);
        outlineRow.addView(switchContainer);

        // 保存引用
        if (isFirstColor) {
            outlineSwitchTrack1 = switchTrack;
            outlineSwitchThumb1 = switchThumb;
            outlineGradientView1 = gradientView;
            outlineRow1 = outlineRow;
            setOutlineSwitchPosition(switchTrack, switchThumb, gradientView, outlineEnabled1);
        } else {
            outlineSwitchTrack2 = switchTrack;
            outlineSwitchThumb2 = switchThumb;
            outlineGradientView2 = gradientView;
            outlineRow2 = outlineRow;
            setOutlineSwitchPosition(switchTrack, switchThumb, gradientView, outlineEnabled2);
        }

        // 点击切换
        trackContainer.setOnClickListener(v -> {
            boolean newState;
            if (isFirstColor) {
                newState = !outlineEnabled1;
                outlineEnabled1 = newState;
                animateOutlineSwitch(outlineSwitchTrack1, outlineSwitchThumb1, outlineGradientView1, newState);
            } else {
                newState = !outlineEnabled2;
                outlineEnabled2 = newState;
                animateOutlineSwitch(outlineSwitchTrack2, outlineSwitchThumb2, outlineGradientView2, newState);
            }
            Log.d("HudEditor", "Outline " + (isFirstColor ? "Primary" : "Secondary") + " = " + newState);
            
            // 可以在这里添加通知原生渲染器的代码
            if (nativeColorUpdateListener != null) {
                // 如果需要将Outline状态传递给原生层，可以扩展接口
            }
        });

        return outlineRow;
    }

    // ===== 新增：Outline 开关动画 =====
    private void animateOutlineSwitch(FrameLayout track, View thumb, UiColorModule.TextureGradientView gradientView, boolean enabled) {
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) thumb.getLayoutParams();
        int startMargin = params.leftMargin;
        int endMargin = enabled ? (dpToPx(35) - dpToPx(14) - dpToPx(2)) / 3 : dpToPx(2) / 3;

        ValueAnimator positionAnim = ValueAnimator.ofInt(startMargin, endMargin);
        positionAnim.setDuration(300);
        positionAnim.addUpdateListener(animation -> {
            params.leftMargin = (int) animation.getAnimatedValue();
            thumb.setLayoutParams(params);
        });
        positionAnim.start();

        ValueAnimator alphaAnim = ValueAnimator.ofFloat(gradientView.getAlpha(), enabled ? 1f : 0f);
        alphaAnim.setDuration(300);
        alphaAnim.addUpdateListener(animation -> {
            float alpha = (float) animation.getAnimatedValue();
            gradientView.setAlpha(alpha);
            if (enabled && alpha > 0.9f) {
                track.setBackgroundColor(Color.TRANSPARENT);
            } else if (!enabled && alpha < 0.1f) {
                track.setBackgroundColor(0xFF444444);
            }
        });
        alphaAnim.start();
    }

    // ===== 新增：设置 Outline 开关初始位置 =====
    private void setOutlineSwitchPosition(FrameLayout track, View thumb, UiColorModule.TextureGradientView gradientView, boolean enabled) {
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) thumb.getLayoutParams();
        if (enabled) {
            params.leftMargin = (dpToPx(35) - dpToPx(14) - dpToPx(2)) / 3;
            gradientView.setAlpha(1f);
            track.setBackgroundColor(Color.TRANSPARENT);
        } else {
            params.leftMargin = dpToPx(2) / 3;
            gradientView.setAlpha(0f);
            track.setBackgroundColor(0xFF444444);
        }
        thumb.setLayoutParams(params);
    }

    // 更新两个颜色选择器的触摸启用状态
    private void updateTouchEnabledStatesForBoth() {
        // 两个颜色选择器都可以独立启用/禁用
        if (hsvColorPicker != null) {
            hsvColorPicker.setEnabled(isColorPickerExpanded);
        }
        if (hsvColorPicker2 != null) {
            hsvColorPicker2.setEnabled(isColorPicker2Expanded);
        }
        
        // 两个滑块都可以独立启用/禁用
        if (hueSliderTrack != null) {
            hueSliderTrack.setEnabled(isColorPickerExpanded);
            hueSliderTrack.setClickable(isColorPickerExpanded);
        }
        if (hueSliderTrack2 != null) {
            hueSliderTrack2.setEnabled(isColorPicker2Expanded);
            hueSliderTrack2.setClickable(isColorPicker2Expanded);
        }
    }

    // 移除原来的 updateTouchEnabledStates 方法，或者保留但重命名
    private void updateTouchEnabledStates() {
        updateTouchEnabledStatesForBoth(); // 直接调用新的方法
    }

    private void createFullColorPicker(final boolean isFirstColor) {
        // 完整的颜色选择器容器
        final LinearLayout fullColorPickerContainerLocal = new LinearLayout(activity);
        fullColorPickerContainerLocal.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams fullContainerParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
        fullContainerParams.setMargins(0, dpToPx(10) / 3, 0, 0);
        fullColorPickerContainerLocal.setLayoutParams(fullContainerParams);
        fullColorPickerContainerLocal.setVisibility(View.GONE);

        // 调色板
        final HSVColorPicker hsvColorPickerLocal = new HSVColorPicker(activity, isFirstColor);
        int paletteWidth = dpToPx(450) / 3;
        int paletteHeight = dpToPx(350) / 3;
        LinearLayout.LayoutParams paletteParams =
                new LinearLayout.LayoutParams(paletteWidth, paletteHeight);
        paletteParams.gravity = Gravity.CENTER_HORIZONTAL;
        paletteParams.setMargins(0, dpToPx(15) / 3, 0, dpToPx(15) / 3);
        hsvColorPickerLocal.setLayoutParams(paletteParams);
        fullColorPickerContainerLocal.addView(hsvColorPickerLocal);

        // 色相滑块布局
        LinearLayout hueSliderLayout = createHueSliderLayout(isFirstColor);
        fullColorPickerContainerLocal.addView(hueSliderLayout);

        // Hex代码行 - 为第二个颜色选择器也添加Hex代码显示
        LinearLayout hexLayout = createHexLayout(isFirstColor);
        fullColorPickerContainerLocal.addView(hexLayout);

        expandPanel.addView(fullColorPickerContainerLocal);

        // 设置初始颜色 - 修复：确保每个颜色选择器有自己的初始状态
        if (isFirstColor) {
            hsvColorPickerLocal.setHue(currentHSV[0]);
            hsvColorPickerLocal.setSaturationAndValue(currentHSV[1], currentHSV[2]);
            hsvColorPicker = hsvColorPickerLocal;
            fullColorPickerContainer = fullColorPickerContainerLocal;
            
            // 更新第一个颜色选择器的Hex代码
            if (hexCode != null) {
                String hex = String.format("#%06X", (0xFFFFFF & currentColor));
                hexCode.setText(hex);
            }
        } else {
            hsvColorPickerLocal.setHue(currentHSV2[0]);
            hsvColorPickerLocal.setSaturationAndValue(currentHSV2[1], currentHSV2[2]);
            hsvColorPicker2 = hsvColorPickerLocal;
            fullColorPickerContainer2 = fullColorPickerContainerLocal;
            
            // 更新第二个颜色选择器的Hex代码
            if (hexCode2 != null) {
                String hex = String.format("#%06X", (0xFFFFFF & currentColor2));
                hexCode2.setText(hex);
            }
        }

        // 设置回调 - 修复：确保回调正确绑定到对应的颜色选择器
        hsvColorPickerLocal.setColorChangeListener(new ColorChangeListener() {
            @Override
            public void onColorChanged(float hue, float saturation, float value, boolean isFirstColorPicker) {
                // 修复：使用局部final变量，避免闭包问题
                final boolean currentIsFirstColor = isFirstColor;
                
                if (currentIsFirstColor) {
                    currentHSV[0] = hue;
                    currentHSV[1] = saturation;
                    currentHSV[2] = value;
                    updateCurrentColor(true);
                    updateHueSliderFromHue(hue, true);
                } else {
                    currentHSV2[0] = hue;
                    currentHSV2[1] = saturation;
                    currentHSV2[2] = value;
                    updateCurrentColor(false);
                    updateHueSliderFromHue(hue, false);
                }
                
                // 通知原生渲染器更新颜色
                if (nativeColorUpdateListener != null) {
                    nativeColorUpdateListener.onColorsUpdated(currentHSV, currentHSV2);
                }
            }
        });

        // 初始化色相滑块位置
        final FrameLayout hueSliderTrackLocal = isFirstColor ? hueSliderTrack : hueSliderTrack2;
        if (hueSliderTrackLocal != null) {
            hueSliderTrackLocal.post(new Runnable() {
                @Override
                public void run() {
                    if (hueSliderTrackLocal.getWidth() > 0) {
                        if (isFirstColor) {
                            updateHueSliderFromHue(currentHSV[0], true);
                        } else {
                            updateHueSliderFromHue(currentHSV2[0], false);
                        }
                    }
                }
            });
        }
    }

    private LinearLayout createHueSliderLayout(final boolean isFirstColor) {
        LinearLayout hueSliderLayout = new LinearLayout(activity);
        hueSliderLayout.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams hueLayoutParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
        hueLayoutParams.setMargins(dpToPx(20) / 3, 0, dpToPx(20) / 3, dpToPx(15) / 3);
        hueSliderLayout.setLayoutParams(hueLayoutParams);

        // 色相滑块轨道
        final FrameLayout hueSliderTrackLocal = new FrameLayout(activity);
        int trackHeightPx = dpToPx(30) / 3;
        LinearLayout.LayoutParams trackParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, trackHeightPx);
        trackParams.setMargins(0, dpToPx(5) / 3, 0, dpToPx(5) / 3);
        hueSliderTrackLocal.setLayoutParams(trackParams);

        // 色相滑块背景（彩虹渐变）
        GradientDrawable hueTrackBg = new GradientDrawable();
        hueTrackBg.setCornerRadius(dpToPx(15) / 3);
        int[] rainbowColors = {
            Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED
        };
        hueTrackBg.setColors(rainbowColors);
        hueTrackBg.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        hueSliderTrackLocal.setBackground(hueTrackBg);

        // 色相滑块拇指 - 修改为比滑轨大1dp
        final View hueSliderThumbLocal = new View(activity);
        int thumbSizePx = trackHeightPx + dpToPx(3); // 比滑轨大1dp
        FrameLayout.LayoutParams thumbParams =
                new FrameLayout.LayoutParams(thumbSizePx, thumbSizePx);
        thumbParams.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        hueSliderThumbLocal.setLayoutParams(thumbParams);

        // 创建圆形滑块背景
        GradientDrawable thumbBg = new GradientDrawable();
        thumbBg.setShape(GradientDrawable.OVAL);
        thumbBg.setColor(Color.WHITE);
        thumbBg.setCornerRadius(thumbSizePx / 2);
        thumbBg.setStroke(dpToPx(2) / 3, 0xFF333333); // 添加边框
        hueSliderThumbLocal.setBackground(thumbBg);
        hueSliderThumbLocal.setElevation(dpToPx(6) / 3);

        hueSliderTrackLocal.addView(hueSliderThumbLocal);
        hueSliderLayout.addView(hueSliderTrackLocal);

        // 保存引用
        if (isFirstColor) {
            hueSliderTrack = hueSliderTrackLocal;
            hueSliderThumb = hueSliderThumbLocal;
        } else {
            hueSliderTrack2 = hueSliderTrackLocal;
            hueSliderThumb2 = hueSliderThumbLocal;
        }

        // 色相滑块触摸事件 - 修复：确保每个滑块只控制对应的颜色选择器
        hueSliderTrackLocal.setOnTouchListener(new View.OnTouchListener() {
            private boolean isSliding = false;
            private float initialTouchX = 0;
            private final boolean currentIsFirstColor = isFirstColor; // 修复：使用final局部变量
            
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                // 如果对应的颜色选择器没有展开，不处理触摸事件
                if ((currentIsFirstColor && !isColorPickerExpanded) || 
                    (!currentIsFirstColor && !isColorPicker2Expanded)) {
                    return false;
                }
                
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        isSliding = true;
                        initialTouchX = event.getX();
                        // 请求父视图不拦截触摸事件
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                        updateHueSliderPosition(event.getX(), currentIsFirstColor);
                        break;
                        
                    case MotionEvent.ACTION_MOVE:
                        if (isSliding) {
                            // 检查是否是水平滑动，如果是则阻止父视图拦截
                            float deltaX = Math.abs(event.getX() - initialTouchX);
                            if (deltaX > dpToPx(5)) {
                                v.getParent().requestDisallowInterceptTouchEvent(true);
                            }
                            updateHueSliderPosition(event.getX(), currentIsFirstColor);
                        }
                        break;
                        
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        isSliding = false;
                        break;
                }
                return true;
            }
        });

        return hueSliderLayout;
    }

    private LinearLayout createHexLayout(final boolean isFirstColor) {
        LinearLayout hexLayout = new LinearLayout(activity);
        hexLayout.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams hexLayoutParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
        hexLayoutParams.setMargins(dpToPx(20) / 3, 0, dpToPx(20) / 3, dpToPx(20) / 3);
        hexLayout.setLayoutParams(hexLayoutParams);
        hexLayout.setGravity(Gravity.CENTER_VERTICAL);
        hexLayout.setPadding(0, dpToPx(8) / 3, 0, dpToPx(8) / 3);

        TextView hexLabel = new TextView(activity);
        hexLabel.setText("Hex");
        hexLabel.setTextColor(Color.rgb(245, 245, 245));
        hexLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        hexLabel.setLayoutParams(
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        FontManager.setFont(hexLabel, "fonts/tenacity.ttf");
        hexLayout.addView(hexLabel);

        // Hex代码框 - 修改为宽度自适应
        final TextView hexCodeLocal = new TextView(activity);
        // 使用WRAP_CONTENT让宽度自适应文字内容
        LinearLayout.LayoutParams hexParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, 
                        LinearLayout.LayoutParams.WRAP_CONTENT);
        hexCodeLocal.setLayoutParams(hexParams);
        
        // 设置初始Hex值
        String initialHex;
        if (isFirstColor) {
            initialHex = "#6699FF"; // 柔和蓝色
        } else {
            initialHex = "#FFB3E5"; // 粉色默认值
        }
        hexCodeLocal.setText(initialHex);
        
        hexCodeLocal.setTextColor(Color.rgb(245, 245, 245));
        hexCodeLocal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hexCodeLocal.setGravity(Gravity.CENTER);
        
        // 设置内边距，让文字周围有适当空间
        int inputPaddingPx = dpToPx(15) / 3;
        hexCodeLocal.setPadding(
            inputPaddingPx, 
            dpToPx(8) / 3,
            inputPaddingPx, 
            dpToPx(8) / 3
        );
        
        // 设置最小高度和最小宽度
        hexCodeLocal.setMinHeight(dpToPx(35) / 3);
        hexCodeLocal.setMinWidth(dpToPx(80) / 3); // 最小宽度保证能显示完整的Hex代码

        // 创建背景
        GradientDrawable hexBg = new GradientDrawable();
        hexBg.setColor(0xFF444444);
        hexBg.setCornerRadius(dpToPx(8) / 3);
        hexBg.setStroke(dpToPx(2) / 3, 0x80FFFFFF);
        hexCodeLocal.setBackground(hexBg);

        hexLayout.addView(hexCodeLocal);

        // 保存引用
        if (isFirstColor) {
            hexCode = hexCodeLocal;
        } else {
            hexCode2 = hexCodeLocal;
        }

        return hexLayout;
    }

    private void updateCurrentColor(boolean isFirstColor) {
        if (isFirstColor) {
            currentColor = Color.HSVToColor(new float[]{currentHSV[0], currentHSV[1], currentHSV[2]});
            logColorUpdate("updateCurrentColor", currentHSV, true);
            
            // 更新颜色预览
            if (colorPreview != null) {
                GradientDrawable previewBg = new GradientDrawable();
                previewBg.setColor(currentColor);
                previewBg.setCornerRadius(dpToPx(8) / 3);
                colorPreview.setBackground(previewBg);
            }
            
            // 更新Hex代码
            if (hexCode != null) {
                String hex = String.format("#%06X", (0xFFFFFF & currentColor));
                hexCode.setText(hex);
            }
        } else {
            currentColor2 = Color.HSVToColor(new float[]{currentHSV2[0], currentHSV2[1], currentHSV2[2]});
            logColorUpdate("updateCurrentColor", currentHSV2, false);
            
            // 更新颜色预览
            if (colorPreview2 != null) {
                GradientDrawable previewBg = new GradientDrawable();
                previewBg.setColor(currentColor2);
                previewBg.setCornerRadius(dpToPx(8) / 3);
                colorPreview2.setBackground(previewBg);
            }
            
            // 更新Hex代码 - 确保第二个颜色选择器也有Hex代码显示
            if (hexCode2 != null) {
                String hex = String.format("#%06X", (0xFFFFFF & currentColor2));
                hexCode2.setText(hex);
            }
        }
    }

    private void updateHueSliderPosition(float touchX, boolean isFirstColor) {
        FrameLayout hueSliderTrackLocal = isFirstColor ? hueSliderTrack : hueSliderTrack2;
        View hueSliderThumbLocal = isFirstColor ? hueSliderThumb : hueSliderThumb2;
        HSVColorPicker hsvColorPickerLocal = isFirstColor ? hsvColorPicker : hsvColorPicker2;
        
        if (hueSliderTrackLocal == null || hueSliderThumbLocal == null || hsvColorPickerLocal == null) {
            return;
        }
        
        float width = hueSliderTrackLocal.getWidth();
        float thumbWidth = hueSliderThumbLocal.getWidth();
        
        if (width <= 0) return;
        
        float x = Math.max(thumbWidth / 2, Math.min(touchX, width - thumbWidth / 2));
        
        float hue = (x - thumbWidth / 2) / (width - thumbWidth) * 360f;
        hue = Math.max(0, Math.min(360, hue));
        
        if (isFirstColor) {
            currentHSV[0] = hue;
        } else {
            currentHSV2[0] = hue;
        }
        
        FrameLayout.LayoutParams params = 
            (FrameLayout.LayoutParams) hueSliderThumbLocal.getLayoutParams();
        params.leftMargin = (int) (x - thumbWidth / 2);
        hueSliderThumbLocal.setLayoutParams(params);
        
        hsvColorPickerLocal.setHue(hue);
        updateCurrentColor(isFirstColor);
        
        // 立即更新C++全局颜色
        if (isFirstColor) {
            nativeUpdateGlobalColors(currentHSV, null);
            logColorUpdate("hueSlider", currentHSV, true);
        } else {
            nativeUpdateGlobalColors(null, currentHSV2);
            logColorUpdate("hueSlider", currentHSV2, false);
        }
        
        // 通知原生渲染器更新颜色
        if (nativeColorUpdateListener != null) {
            nativeColorUpdateListener.onColorsUpdated(currentHSV, currentHSV2);
        }
    }

    private void updateHueSliderFromHue(float hue, boolean isFirstColor) {
        FrameLayout hueSliderTrackLocal = isFirstColor ? hueSliderTrack : hueSliderTrack2;
        View hueSliderThumbLocal = isFirstColor ? hueSliderThumb : hueSliderThumb2;
        
        if (hueSliderTrackLocal == null || hueSliderThumbLocal == null) {
            return;
        }
        
        float width = hueSliderTrackLocal.getWidth();
        float thumbWidth = hueSliderThumbLocal.getWidth();
        
        if (width <= 0) return;
        
        float x = (hue / 360f) * (width - thumbWidth) + thumbWidth / 2;
        x = Math.max(thumbWidth / 2, Math.min(x, width - thumbWidth / 2));
        
        FrameLayout.LayoutParams params = 
            (FrameLayout.LayoutParams) hueSliderThumbLocal.getLayoutParams();
        params.leftMargin = (int) (x - thumbWidth / 2);
        hueSliderThumbLocal.setLayoutParams(params);
    }

    // 添加动画的展开方法
    private void expandFullColorPickerWithAnimation(boolean isFirstColor) {
        LinearLayout container = isFirstColor ? fullColorPickerContainer : fullColorPickerContainer2;
        View preview = isFirstColor ? colorPreview : colorPreview2;
        
        if (container != null && preview != null) {
            // 隐藏预览块
            preview.setVisibility(View.INVISIBLE);
            
            // 显示容器但先设置为不可见，准备动画
            container.setVisibility(View.VISIBLE);
            container.setAlpha(0f);
            
            // 创建从右上角到左下角的缩放动画
            ScaleAnimation scaleAnimation = new ScaleAnimation(
                0f, 1f, // X轴从0缩放到1
                0f, 1f, // Y轴从0缩放到1
                Animation.RELATIVE_TO_SELF, 1f, // 缩放中心X为右侧
                Animation.RELATIVE_TO_SELF, 0f  // 缩放中心Y为顶部
            );
            
            scaleAnimation.setDuration(300);
            scaleAnimation.setFillAfter(true);
            
            // 同时添加淡入效果
            container.animate()
                .alpha(1f)
                .setDuration(300)
                .start();
            
            container.startAnimation(scaleAnimation);
            
            // 动画结束后通知高度变化
            container.postDelayed(() -> {
                if (heightChangeListener != null) {
                    heightChangeListener.onHeightChanged();
                }
            }, 300);
        }
        
        // 更新触摸状态
        updateTouchEnabledStates();
    }

    // 添加动画的收起方法
    private void collapseFullColorPickerWithAnimation(boolean isFirstColor) {
        LinearLayout container = isFirstColor ? fullColorPickerContainer : fullColorPickerContainer2;
        View preview = isFirstColor ? colorPreview : colorPreview2;
        
        if (container != null && preview != null) {
            // 创建从完整大小缩放到右上角的动画
            ScaleAnimation scaleAnimation = new ScaleAnimation(
                1f, 0f, // X轴从1缩放到0
                1f, 0f, // Y轴从1缩放到0
                Animation.RELATIVE_TO_SELF, 1f, // 缩放中心X为右侧
                Animation.RELATIVE_TO_SELF, 0f  // 缩放中心Y为顶部
            );
            
            scaleAnimation.setDuration(300);
            scaleAnimation.setFillAfter(true);
            
            // 同时添加淡出效果
            container.animate()
                .alpha(0f)
                .setDuration(300)
                .start();
            
            container.startAnimation(scaleAnimation);
            
            // 动画结束后隐藏容器并显示预览块
            container.postDelayed(new Runnable() {
                @Override
                public void run() {
                    container.setVisibility(View.GONE);
                    preview.setVisibility(View.VISIBLE);
                    
                    // 更新颜色预览为选中的颜色
                    GradientDrawable previewBg = new GradientDrawable();
                    if (isFirstColor) {
                        previewBg.setColor(currentColor);
                    } else {
                        previewBg.setColor(currentColor2);
                    }
                    previewBg.setCornerRadius(dpToPx(8) / 3);
                    preview.setBackground(previewBg);
                    
                    // 重置容器的缩放和透明度，为下次动画做准备
                    container.setScaleX(1f);
                    container.setScaleY(1f);
                    container.setAlpha(1f);
                    
                    // 动画结束后通知高度变化
                    if (heightChangeListener != null) {
                        heightChangeListener.onHeightChanged();
                    }
                }
            }, 300);
        }
        
        // 更新触摸状态
        updateTouchEnabledStates();
    }

    private void setupColorPickerCallbacks() {
        // 第一个颜色选择器的回调
        if (hsvColorPicker != null) {
            hsvColorPicker.setColorChangeListener(new ColorChangeListener() {
                @Override
                public void onColorChanged(float hue, float saturation, float value, boolean isFirstColorPicker) {
                    currentHSV[0] = hue;
                    currentHSV[1] = saturation;
                    currentHSV[2] = value;
                    updateCurrentColor(true);
                    
                    // 立即更新C++全局颜色
                    nativeUpdateGlobalColors(currentHSV, null);
                    logColorUpdate("colorPicker1", currentHSV, true);
                    
                    // 通知原生渲染器更新颜色
                    if (nativeColorUpdateListener != null) {
                        nativeColorUpdateListener.onColorsUpdated(currentHSV, currentHSV2);
                    }
                }
            });
        }
        
        // 第二个颜色选择器的回调
        if (hsvColorPicker2 != null) {
            hsvColorPicker2.setColorChangeListener(new ColorChangeListener() {
                @Override
                public void onColorChanged(float hue, float saturation, float value, boolean isFirstColorPicker) {
                    currentHSV2[0] = hue;
                    currentHSV2[1] = saturation;
                    currentHSV2[2] = value;
                    updateCurrentColor(false);
                    
                    // 立即更新C++全局颜色
                    nativeUpdateGlobalColors(null, currentHSV2);
                    logColorUpdate("colorPicker2", currentHSV2, false);
                    
                    // 通知原生渲染器更新颜色
                    if (nativeColorUpdateListener != null) {
                        nativeColorUpdateListener.onColorsUpdated(currentHSV, currentHSV2);
                    }
                }
            });
        }
    }

    private int dpToPx(int dp) {
        return (int) (dp * activity.getResources().getDisplayMetrics().density * 0.8f);
    }

    // 调试日志方法
    private void logColorUpdate(String source, float[] hsv, boolean isFirstColor) {
        Log.d("ColorUpdate", source + " - " + (isFirstColor ? "Blue" : "Pink") + 
              " HSV: " + hsv[0] + ", " + hsv[1] + ", " + hsv[2]);
    }

    // 获取当前选择的颜色
    public int getSelectedColor(boolean isFirstColor) {
        return isFirstColor ? currentColor : currentColor2;
    }

    // 获取当前HSV值
    public float[] getCurrentHSV(boolean isFirstColor) {
        return isFirstColor ? currentHSV.clone() : currentHSV2.clone();
    }
    
    // ===== 新增：获取 Outline 状态 =====
    public boolean isOutlineEnabled(boolean isFirstColor) {
        return isFirstColor ? outlineEnabled1 : outlineEnabled2;
    }
    
    // ===== 新增：设置 Outline 状态 =====
    public void setOutlineEnabled(boolean isFirstColor, boolean enabled) {
        if (isFirstColor) {
            if (outlineEnabled1 != enabled) {
                outlineEnabled1 = enabled;
                if (outlineSwitchTrack1 != null && outlineSwitchThumb1 != null && outlineGradientView1 != null) {
                    animateOutlineSwitch(outlineSwitchTrack1, outlineSwitchThumb1, outlineGradientView1, enabled);
                }
            }
        } else {
            if (outlineEnabled2 != enabled) {
                outlineEnabled2 = enabled;
                if (outlineSwitchTrack2 != null && outlineSwitchThumb2 != null && outlineGradientView2 != null) {
                    animateOutlineSwitch(outlineSwitchTrack2, outlineSwitchThumb2, outlineGradientView2, enabled);
                }
            }
        }
    }
    
    // 设置颜色（用于外部更新）
    public void setColors(float[] blueColorHSV, float[] pinkColorHSV) {
        if (blueColorHSV != null && blueColorHSV.length == 3) {
            currentHSV = blueColorHSV.clone();
            updateCurrentColor(true);
            if (hsvColorPicker != null) {
                hsvColorPicker.setHue(blueColorHSV[0]);
                hsvColorPicker.setSaturationAndValue(blueColorHSV[1], blueColorHSV[2]);
                updateHueSliderFromHue(blueColorHSV[0], true);
            }
        }
        
        if (pinkColorHSV != null && pinkColorHSV.length == 3) {
            currentHSV2 = pinkColorHSV.clone();
            updateCurrentColor(false);
            if (hsvColorPicker2 != null) {
                hsvColorPicker2.setHue(pinkColorHSV[0]);
                hsvColorPicker2.setSaturationAndValue(pinkColorHSV[1], pinkColorHSV[2]);
                updateHueSliderFromHue(pinkColorHSV[0], false);
            }
        }
        
        // 同时更新C++全局颜色
        nativeUpdateGlobalColors(blueColorHSV, pinkColorHSV);
        
        // 通知原生渲染器更新颜色
        if (nativeColorUpdateListener != null) {
            nativeColorUpdateListener.onColorsUpdated(currentHSV, currentHSV2);
        }
        
        // 颜色变化可能影响布局高度，通知外部
        if (heightChangeListener != null) {
            expandPanel.post(() -> heightChangeListener.onHeightChanged());
        }
    }
    
    // 重置为默认颜色
    public void resetToDefaultColors() {
        float[] defaultBlue = {210.0f, 0.4f, 1.0f};  // 柔和蓝色
        float[] defaultPink = {330.0f, 0.3f, 1.0f};  // 柔和粉色
        
        setColors(defaultBlue, defaultPink);
    }
    
    // 清理资源
    public void cleanup() {
        if (hsvColorPicker != null) {
            hsvColorPicker.cleanup();
            hsvColorPicker = null;
        }
        if (hsvColorPicker2 != null) {
            hsvColorPicker2.cleanup();
            hsvColorPicker2 = null;
        }
        if (fullColorPickerContainer != null) {
            expandPanel.removeView(fullColorPickerContainer);
            fullColorPickerContainer = null;
        }
        if (fullColorPickerContainer2 != null) {
            expandPanel.removeView(fullColorPickerContainer2);
            fullColorPickerContainer2 = null;
        }
        
        colorPreview = null;
        colorPreview2 = null;
        hexCode = null;
        hexCode2 = null;
        hueSliderTrack = null;
        hueSliderTrack2 = null;
        hueSliderThumb = null;
        hueSliderThumb2 = null;
        
        // ===== 新增：清理 Outline 相关引用 =====
        outlineRow1 = null;
        outlineRow2 = null;
        outlineSwitchTrack1 = null;
        outlineSwitchTrack2 = null;
        outlineSwitchThumb1 = null;
        outlineSwitchThumb2 = null;
        outlineGradientView1 = null;
        outlineGradientView2 = null;
        
        nativeColorUpdateListener = null;
        heightChangeListener = null;
    }
    
    // 获取颜色选择器面板的实际高度
    public int getExpandedHeight() {
        int totalHeight = 0;
        
        // 基础高度 - Mark Color 行的高度
        totalHeight += dpToPx(80) / 3; // 第一个颜色选择器行
        
        // ===== 新增：加上第一个 Outline 行的高度 =====
        totalHeight += dpToPx(80) / 3;
        
        // 如果第一个颜色选择器展开，添加其高度
        if (isColorPickerExpanded && fullColorPickerContainer != null) {
            // 测量颜色选择器容器的高度
            fullColorPickerContainer.measure(
                View.MeasureSpec.makeMeasureSpec(fullColorPickerContainer.getWidth(), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            );
            totalHeight += fullColorPickerContainer.getMeasuredHeight();
        }
        
        // 第二个颜色选择器行的高度
        totalHeight += dpToPx(80) / 3;
        
        // ===== 新增：加上第二个 Outline 行的高度 =====
        totalHeight += dpToPx(80) / 3;
        
        // 如果第二个颜色选择器展开，添加其高度
        if (isColorPicker2Expanded && fullColorPickerContainer2 != null) {
            // 测量颜色选择器容器的高度
            fullColorPickerContainer2.measure(
                View.MeasureSpec.makeMeasureSpec(fullColorPickerContainer2.getWidth(), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            );
            totalHeight += fullColorPickerContainer2.getMeasuredHeight();
        }
        
        // 添加额外的3dp边距
        totalHeight += dpToPx(3) / 3;
        
        return totalHeight;
    }

    // 添加一个公共方法来检查是否有颜色选择器展开
    public boolean hasExpandedColorPicker() {
        return isColorPickerExpanded || isColorPicker2Expanded;
    }
}