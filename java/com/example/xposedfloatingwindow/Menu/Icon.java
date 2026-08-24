package com.example.xposedfloatingwindow.Menu;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.PixelFormat;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.example.xposedfloatingwindow.FontManager;

import java.io.InputStream;

public class Icon {
    private static final int DRAG_THRESHOLD_DP = 5;
    private static final int ICON_SIZE_DP = 48;
    private static final int TEXT_SIZE_SP = 20;
    
    private static Activity activity;
    private static WindowManager windowManager;
    private static WindowManager.LayoutParams mainwindowParams;
    private static LinearLayout floatingContainer;
    private static ImageView floatingView;
    private static TextView floatingText;
    
    private static Bitmap mergedBitmapCache = null;
    
    public static void setActivity2(Activity context) {
        activity = context;
    }
    
    public static void startIcon() {
        if (activity == null) {
            throw new IllegalStateException("Activity is null. Please call setActivity() first.");
        }
        addFloatingWindow2();
    }
    
    private static void addFloatingWindow2() {
        try {
            windowManager = (WindowManager) activity.getSystemService(Activity.WINDOW_SERVICE);
            
            DisplayMetrics metrics = new DisplayMetrics();
            activity.getDisplay().getRealMetrics(metrics);
            int screenWidth = metrics.widthPixels;
            int screenHeight = metrics.heightPixels;

            int iconSizePx = dpToPx(ICON_SIZE_DP);

            floatingContainer = new LinearLayout(activity);
            floatingContainer.setOrientation(LinearLayout.VERTICAL);
            floatingContainer.setGravity(Gravity.CENTER_HORIZONTAL);

            floatingView = new ImageView(activity);
            floatingView.setScaleType(ImageView.ScaleType.FIT_XY);

            floatingText = new TextView(activity);
            floatingText.setText("Opai");
            floatingText.setTextSize(TEXT_SIZE_SP);
            floatingText.setTextColor(0xFFF2BCA7);
            floatingText.setGravity(Gravity.CENTER);
            floatingText.setSingleLine(true);
            
            floatingText.setPadding(0, dpToPx(0), 0, dpToPx(5));
            floatingText.setIncludeFontPadding(true);
        
            FontManager.setFont(floatingText, "fonts/Icon2.ttf");
// 在设置 floatingText 的属性和内容后，添加以下代码：

// 创建渐显动画
android.view.animation.AlphaAnimation fadeIn = new android.view.animation.AlphaAnimation(0.0f, 1.0f);
fadeIn.setDuration(500); // 0.5秒
fadeIn.setFillAfter(true); // 动画结束后保持状态

// 启动动画
floatingText.startAnimation(fadeIn);
            // 加载合并图片
            Bitmap scaledBitmap = loadAndMergeBitmaps(iconSizePx, iconSizePx);
            if (scaledBitmap != null) {
                floatingView.setImageBitmap(scaledBitmap);
            } else {
                // 如果加载失败，使用默认图标
                Bitmap defaultBitmap = loadDefaultBitmap(iconSizePx, iconSizePx);
                if (defaultBitmap != null) {
                    floatingView.setImageBitmap(defaultBitmap);
                    floatingView.setColorFilter(0xFFF2BCA7);
                }
            }

            mainwindowParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, 
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_DRAWN_APPLICATION,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH |
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS |
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            );

            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(iconSizePx, iconSizePx);
            iconParams.gravity = Gravity.CENTER_HORIZONTAL;
            
            LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, 
                LinearLayout.LayoutParams.WRAP_CONTENT
            );
            textParams.gravity = Gravity.CENTER_HORIZONTAL;
            textParams.topMargin = dpToPx(0);

            floatingContainer.addView(floatingView, iconParams);
            floatingContainer.addView(floatingText, textParams);

            mainwindowParams.gravity = Gravity.TOP | Gravity.START;
            mainwindowParams.x = (screenWidth - iconSizePx) / 2;
            mainwindowParams.y = (screenHeight - (iconSizePx + dpToPx(30))) / 2 - dpToPx(70);

            floatingContainer.setOnTouchListener(null);

            floatingContainer.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    removeFloatingWindow();
                }
            });

            windowManager.addView(floatingContainer, mainwindowParams);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    public static void removeFloatingWindow() {
        if (windowManager != null) {
            try {
                if (floatingContainer != null) {
                    windowManager.removeView(floatingContainer);
                    floatingContainer = null;
                    floatingView = null;
                    floatingText = null;
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
    
    private static void updateFloatingWindowPosition() {
        if (windowManager != null && floatingContainer != null) {
            windowManager.updateViewLayout(floatingContainer, mainwindowParams);
        }
    }

    private static Bitmap loadAndMergeBitmaps(int widthPx, int heightPx) {
        if (mergedBitmapCache != null) {
            return mergedBitmapCache;
        }
        
        try {
            ClassLoader moduleClassLoader = Icon.class.getClassLoader();
            if (moduleClassLoader == null) {
                return null;
            }
            
            // 图片资源路径
            String[] assetPaths = {
                "assets/png/Animations/1.png",
                "assets/png/Animations/2.png", 
                "assets/png/Animations/3.png",
                "assets/png/Animations/4.png"
            };
            
            int[] colorFilters = {
                0xFFF2BCA7, // 1.png
                0xFFCD9178, // 2.png
                0xFFE1AA91, // 3.png
                0xFFF2BCA7  // 4.png
            };
            
            // 创建合并的位图
            Bitmap mergedBitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(mergedBitmap);
            
            boolean success = false;
            
            // 按顺序加载并绘制图片
            for (int i = 0; i < 4; i++) {
                try {
                    InputStream is = moduleClassLoader.getResourceAsStream(assetPaths[i]);
                    if (is != null) {
                        Bitmap originalBitmap = BitmapFactory.decodeStream(is);
                        if (originalBitmap != null) {
                            // 缩放图片
                            Bitmap scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, widthPx, heightPx, true);
                            
                            // 应用颜色滤镜
                            Bitmap coloredBitmap = applyColorFilterToBitmap(scaledBitmap, colorFilters[i]);
                            
                            // 绘制到合并的位图上
                            canvas.drawBitmap(coloredBitmap, 0, 0, null);
                            
                            // 回收临时位图
                            if (scaledBitmap != coloredBitmap) {
                                scaledBitmap.recycle();
                            }
                            originalBitmap.recycle();
                            coloredBitmap.recycle();
                            
                            success = true;
                        }
                        is.close();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
            
            if (success) {
                mergedBitmapCache = mergedBitmap;
                return mergedBitmapCache;
            } else {
                mergedBitmap.recycle();
                return null;
            }
            
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
    
    private static Bitmap applyColorFilterToBitmap(Bitmap bitmap, int color) {
        Bitmap result = Bitmap.createBitmap(bitmap.getWidth(), bitmap.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        Paint paint = new Paint();
        
        // 使用PorterDuff颜色滤镜
        paint.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(bitmap, 0, 0, paint);
        
        return result;
    }
    
    private static Bitmap loadDefaultBitmap(int widthPx, int heightPx) {
        try {
            ClassLoader moduleClassLoader = Icon.class.getClassLoader();
            if (moduleClassLoader == null) {
                return null;
            }
            
            // 尝试加载原始logo作为备用
            InputStream is = moduleClassLoader.getResourceAsStream("assets/png/logo2.png");
            if (is != null) {
                Bitmap originalBitmap = BitmapFactory.decodeStream(is);
                if (originalBitmap != null) {
                    Bitmap scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, widthPx, heightPx, true);
                    originalBitmap.recycle();
                    return scaledBitmap;
                }
            }
            
            return null;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
    
    private static int dpToPx(int dp) {
        if (activity == null) {
            throw new IllegalStateException("Activity is null. Please call setActivity() first.");
        }
        DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
        return (int) (dp * metrics.density);
    }
}