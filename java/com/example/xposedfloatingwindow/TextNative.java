// TextNative.java
package com.example.xposedfloatingwindow;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.opengl.GLES32;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.util.AttributeSet;
import android.util.Log;
import android.graphics.PixelFormat;
import android.animation.ValueAnimator;
import android.view.animation.AccelerateDecelerateInterpolator;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class TextNative {
    
    // JNI接口类
    public static class TextColorJNI {
        static {
            System.loadLibrary("libajarAI");
        }

        // 初始化Native渲染器
        public static native long nativeCreateRenderer();
        public static native void nativeDestroyRenderer(long nativePtr);

        // 纹理管理
        public static native void nativeUpdateTextTexture(long nativePtr, Bitmap bitmap);
        public static native void nativeUpdateBorderTexture(long nativePtr, Bitmap bitmap);
        public static native int nativeGetTextureId(long nativePtr);

        // 渲染设置
        public static native void nativeSetViewport(long nativePtr, int width, int height);
        public static native void nativeRenderText(long nativePtr, float[] mvpMatrix, 
                                                 float textColorR, float textColorG, 
                                                 float textColorB, float textColorA);
        
        // 修改：带混合因子的渲染方法
        public static native void nativeRenderTextWithGradient(long nativePtr, float[] mvpMatrix, 
                                                             float mixFactor);

        // 修改：带混合因子的边框渲染
        public static native void nativeRenderBorder(long nativePtr, float[] mvpMatrix, 
                                                   float mixFactor);

        // 着色器管理
        public static native boolean nativeInitShaders(long nativePtr);
    }

    // OpenGL ES渲染视图类 - 渲染文字和边框
    public static class DVDTextGLView extends GLSurfaceView implements GLSurfaceView.Renderer {
        private static final String TAG = "DVDTextGLView";
        
        private long mNativeRendererPtr;
        private String text = "DVD水印";
        private int textColor = Color.WHITE;
        private boolean textureDirty = true;
        private boolean borderTextureDirty = true;
        
        // 视图尺寸
        private int viewWidth = 1;
        private int viewHeight = 1;
        
        // 边框相关
        private int borderColor = Color.WHITE;
        private float borderWidth = 1.5f;
        
        // 字体相关
        private Typeface customTypeface;
        private static final String FONT_PATH = "fonts/tenacity.ttf";
        
        // 投影矩阵
        private final float[] mvpMatrix = new float[16];
        
        // 新增：混合因子和动画
        private float mixFactor = 0.0f; // 混合因子 (0.0=白色, 1.0=渐变色)
        private ValueAnimator mixFactorAnimator;
        
        public DVDTextGLView(Context context) {
            super(context);
            initFont();
            init();
        }

        public DVDTextGLView(Context context, AttributeSet attrs) {
            super(context, attrs);
            initFont();
            init();
        }

        private void initFont() {
            try {
                customTypeface = FontManager.getFont(FONT_PATH);
                if (customTypeface != null) {
                    Log.d(TAG, "自定义字体加载成功: " + FONT_PATH);
                } else {
                    Log.w(TAG, "自定义字体加载失败，使用默认字体");
                    customTypeface = Typeface.DEFAULT;
                }
            } catch (Exception e) {
                Log.e(TAG, "字体初始化失败: " + e.getMessage());
                customTypeface = Typeface.DEFAULT;
            }
        }

        private void init() {
            // 设置使用OpenGL ES 3.2
            setEGLContextClientVersion(3);
            setEGLConfigChooser(8, 8, 8, 8, 16, 0);
            setRenderer(this);
            setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
            
            // 设置Z轴平移，确保在正确层级显示
            setZOrderOnTop(true);
            getHolder().setFormat(PixelFormat.TRANSLUCENT);
            
            // 初始化投影矩阵
            Matrix.setIdentityM(mvpMatrix, 0);
        }

        public void setText(String text) {
            if (!this.text.equals(text)) {
                this.text = text;
                textureDirty = true;
                requestRender();
            }
        }

        public void setTextColor(int color) {
            if (this.textColor != color) {
                this.textColor = color;
                requestRender();
            }
        }
        
        /**
         * 设置混合因子
         */
        public void setMixFactor(float factor) {
            if (this.mixFactor != factor) {
                this.mixFactor = factor;
                requestRender();
            }
        }
        
        public float getMixFactor() {
            return mixFactor;
        }
        
        /**
         * 动画过渡混合因子
         */
        public void animateMixFactor(float targetFactor, long duration) {
            if (mixFactorAnimator != null && mixFactorAnimator.isRunning()) {
                mixFactorAnimator.cancel();
            }
            
            mixFactorAnimator = ValueAnimator.ofFloat(mixFactor, targetFactor);
            mixFactorAnimator.setDuration(duration);
            mixFactorAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
            mixFactorAnimator.addUpdateListener(animation -> {
                mixFactor = (float) animation.getAnimatedValue();
                requestRender();
            });
            mixFactorAnimator.start();
        }
        
        /**
         * 设置边框颜色
         */
        public void setBorderColor(int color) {
            if (this.borderColor != color) {
                this.borderColor = color;
                borderTextureDirty = true;
                requestRender();
            }
        }
        
        /**
         * 设置边框宽度
         */
        public void setBorderWidth(float width) {
            if (this.borderWidth != width) {
                this.borderWidth = width;
                borderTextureDirty = true;
                requestRender();
            }
        }
        
        /**
         * 设置自定义字体
         */
        public void setCustomTypeface(Typeface typeface) {
            if (this.customTypeface != typeface) {
                this.customTypeface = typeface;
                textureDirty = true;
                requestRender();
            }
        }
        
        /**
         * 设置字体路径
         */
        public void setFontPath(String fontPath) {
            try {
                Typeface newTypeface = FontManager.getFont(fontPath);
                if (newTypeface != null) {
                    setCustomTypeface(newTypeface);
                    Log.d(TAG, "字体路径设置成功: " + fontPath);
                }
            } catch (Exception e) {
                Log.e(TAG, "设置字体路径失败: " + fontPath + ", 错误: " + e.getMessage());
            }
        }

        @Override
        public void onSurfaceCreated(GL10 gl, EGLConfig config) {
            Log.d(TAG, "OpenGL ES 3.2 Surface Created");
            
            // 检查OpenGL ES版本
            String version = GLES32.glGetString(GLES32.GL_VERSION);
            String renderer = GLES32.glGetString(GLES32.GL_RENDERER);
            Log.d(TAG, "OpenGL ES Version: " + version);
            Log.d(TAG, "OpenGL ES Renderer: " + renderer);
            
            // 创建Native渲染器
            mNativeRendererPtr = TextColorJNI.nativeCreateRenderer();
            if (mNativeRendererPtr == 0) {
                Log.e(TAG, "Failed to create native renderer");
                return;
            }
            
            GLES32.glClearColor(0.0f, 0.0f, 0.0f, 0.0f);
            GLES32.glEnable(GLES32.GL_BLEND);
            GLES32.glBlendFunc(GLES32.GL_SRC_ALPHA, GLES32.GL_ONE_MINUS_SRC_ALPHA);
            
            // 检查OpenGL错误
            int error = GLES32.glGetError();
            if (error != GLES32.GL_NO_ERROR) {
                Log.e(TAG, "OpenGL error after surface creation: " + error);
            }
            
            Log.d(TAG, "Native OpenGL ES 3.2 initialization completed");
        }

        @Override
        public void onSurfaceChanged(GL10 gl, int width, int height) {
            Log.d(TAG, "Surface changed: " + width + "x" + height);
            this.viewWidth = width;
            this.viewHeight = height;
            
            if (mNativeRendererPtr != 0) {
                TextColorJNI.nativeSetViewport(mNativeRendererPtr, width, height);
            }
            
            // 更新投影矩阵
            Matrix.orthoM(mvpMatrix, 0, -1.0f, 1.0f, -1.0f, 1.0f, -1.0f, 1.0f);
            
            // 视图尺寸改变时重新生成纹理
            textureDirty = true;
            borderTextureDirty = true;
        }

        @Override
        public void onDrawFrame(GL10 gl) {
            GLES32.glClear(GLES32.GL_COLOR_BUFFER_BIT);
            
            if (mNativeRendererPtr == 0) {
                Log.e(TAG, "Native renderer not initialized, skipping frame");
                return;
            }
            
            if (textureDirty) {
                generateTextTexture();
                textureDirty = false;
            }
            
            if (borderTextureDirty) {
                generateBorderTexture();
                borderTextureDirty = false;
            }
            
            // 使用混合因子渲染边框和文字
            TextColorJNI.nativeRenderBorder(mNativeRendererPtr, mvpMatrix, mixFactor);
            TextColorJNI.nativeRenderTextWithGradient(mNativeRendererPtr, mvpMatrix, mixFactor);
            
            // 检查OpenGL错误
            int error = GLES32.glGetError();
            if (error != GLES32.GL_NO_ERROR) {
                Log.e(TAG, "OpenGL error after rendering: " + error);
            }
        }

        private void generateTextTexture() {
            if (text.isEmpty()) return;
            
            try {
                // 根据视图尺寸动态调整纹理大小
                int textureWidth = Math.max(256, viewWidth * 2);
                int textureHeight = Math.max(64, viewHeight * 2);
                
                Bitmap bitmap = Bitmap.createBitmap(textureWidth, textureHeight, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bitmap);
                
                // 设置透明背景
                canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR);
                
                // 绘制文字 - 使用自定义字体
                Paint paint = new Paint();
                paint.setColor(Color.WHITE); // 文字颜色设为白色，渐变效果在着色器中处理
                
                // 动态计算字体大小
                float textSize = textureHeight * 0.8f;
                
                paint.setTextSize(textSize);
                paint.setAntiAlias(true);
                paint.setFilterBitmap(true);
                
                // 使用自定义字体
                if (customTypeface != null) {
                    paint.setTypeface(customTypeface);
                } else {
                    paint.setTypeface(Typeface.DEFAULT);
                }
                
                paint.setFakeBoldText(false);
                paint.setTextAlign(Paint.Align.CENTER);
                
                // 计算文字位置（垂直居中）
                float x = textureWidth / 2f;
                float y = textureHeight / 2f - (paint.descent() + paint.ascent()) / 2f;
                
                // 测量文字宽度，如果太宽就缩小字体
                float textWidth = paint.measureText(text);
                float maxTextWidth = textureWidth * 0.9f;
                
                if (textWidth > maxTextWidth) {
                    float scale = maxTextWidth / textWidth;
                    textSize *= scale;
                    paint.setTextSize(textSize);
                    y = textureHeight / 2f - (paint.descent() + paint.ascent()) / 2f;
                }
                
                canvas.drawText(text, x, y, paint);
                
                // 通过JNI上传纹理到Native层
                if (mNativeRendererPtr != 0) {
                    TextColorJNI.nativeUpdateTextTexture(mNativeRendererPtr, bitmap);
                }
                
                bitmap.recycle();
                
                Log.d(TAG, String.format("文字纹理生成: %dx%d, 字体大小: %.1f", 
                        textureWidth, textureHeight, textSize));
                
            } catch (Exception e) {
                Log.e(TAG, "生成文字纹理失败: " + e.getMessage());
            }
        }

        private void generateBorderTexture() {
            try {
                int textureWidth = viewWidth;
                int textureHeight = viewHeight;
                
                if (textureWidth <= 0 || textureHeight <= 0) {
                    textureWidth = 65; // 默认宽度
                    textureHeight = 25; // 默认高度
                }
                
                Bitmap bitmap = Bitmap.createBitmap(textureWidth, textureHeight, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bitmap);
                
                // 设置透明背景
                canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR);
                
                // 绘制边框
                Paint borderPaint = new Paint();
                borderPaint.setStyle(Paint.Style.STROKE);
                borderPaint.setStrokeWidth(dpToPx(borderWidth));
                borderPaint.setColor(borderColor);
                borderPaint.setAntiAlias(true);
                
                // 绘制圆角矩形边框
                float cornerRadius = dpToPx(3);
                float padding = dpToPx(borderWidth) / 2;
                canvas.drawRoundRect(padding, padding, 
                                   textureWidth - padding, textureHeight - padding, 
                                   cornerRadius, cornerRadius, borderPaint);
                
                // 通过JNI上传边框纹理到Native层
                if (mNativeRendererPtr != 0) {
                    TextColorJNI.nativeUpdateBorderTexture(mNativeRendererPtr, bitmap);
                }
                
                bitmap.recycle();
                
                Log.d(TAG, String.format("边框纹理生成: %dx%d, 边框宽度: %.1f", 
                        textureWidth, textureHeight, borderWidth));
                
            } catch (Exception e) {
                Log.e(TAG, "生成边框纹理失败: " + e.getMessage());
            }
        }
        
        private int dpToPx(float dp) {
            return (int) (dp * getContext().getResources().getDisplayMetrics().density);
        }
        
        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            // 清理Native资源
            if (mNativeRendererPtr != 0) {
                TextColorJNI.nativeDestroyRenderer(mNativeRendererPtr);
                mNativeRendererPtr = 0;
            }
            // 清理动画
            if (mixFactorAnimator != null && mixFactorAnimator.isRunning()) {
                mixFactorAnimator.cancel();
            }
        }
        
        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            // 视图尺寸改变时重新生成纹理
            textureDirty = true;
            borderTextureDirty = true;
            requestRender();
        }
        
        /**
         * 获取Native渲染器指针（用于调试）
         */
        public long getNativeRendererPtr() {
            return mNativeRendererPtr;
        }
        
        /**
         * 强制重新生成纹理
         */
        public void forceTextureUpdate() {
            textureDirty = true;
            borderTextureDirty = true;
            requestRender();
        }
        
        /**
         * 设置视图尺寸
         */
        public void setViewSize(int width, int height) {
            this.viewWidth = width;
            this.viewHeight = height;
            textureDirty = true;
            borderTextureDirty = true;
            requestRender();
        }
        
        /**
         * 获取当前文本
         */
        public String getText() {
            return text;
        }
        
        /**
         * 获取当前文字颜色
         */
        public int getTextColor() {
            return textColor;
        }
        
        /**
         * 获取边框颜色
         */
        public int getBorderColor() {
            return borderColor;
        }
    }
}