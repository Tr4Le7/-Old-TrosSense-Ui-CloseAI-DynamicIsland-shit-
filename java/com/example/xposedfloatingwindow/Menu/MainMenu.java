package com.example.xposedfloatingwindow.Menu;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.example.xposedfloatingwindow.FontManager;

import java.io.InputStream;

public class MainMenu {
    private static final int MENU_TEXT_SIZE_SP = 8; // 菜单文字大小
    private static final int MENU_CORNER_RADIUS_DP = 10; // 圆角半径
    private static final int MENU_WIDTH_DP = 120; // 增加宽度以容纳图标
    private static final int MENU_HEIGHT_DP = 110; // 增加高度以容纳更多菜单项
    private static final int MENU_ITEM_MARGIN_DP = 5; // 菜单项间距
    private static final int ICON_SIZE_DP = 9; // 图标大小，比文字大1
    private static final int FADE_IN_DURATION = 350; // 渐显时长1秒
    
    private static Activity activity;
    public static WindowManager windowManager;
    public static WindowManager.LayoutParams mainwindowParams;
    public static LinearLayout floatingContainer;
    private static LinearLayout menuContainer;
    
    public static void setActivity3(Activity context) {
        activity = context;
    }
    
    public static void startmenu() {
        if (activity == null) {
            throw new IllegalStateException("Activity is null. Please call setActivity() first.");
        }
        addFloatingWindow2();
    }
    
    private static void addFloatingWindow2() {
        try {
            windowManager = (WindowManager) activity.getSystemService(Activity.WINDOW_SERVICE);
            
            // 获取屏幕尺寸
            DisplayMetrics metrics = new DisplayMetrics();
            activity.getDisplay().getRealMetrics(metrics);
            int screenWidth = metrics.widthPixels;
            int screenHeight = metrics.heightPixels;

            // 创建容器布局
            floatingContainer = new LinearLayout(activity);
            floatingContainer.setOrientation(LinearLayout.VERTICAL);
            floatingContainer.setGravity(Gravity.CENTER_HORIZONTAL);

            // 创建菜单容器
            menuContainer = new LinearLayout(activity);
            menuContainer.setOrientation(LinearLayout.VERTICAL);
            menuContainer.setGravity(Gravity.CENTER_HORIZONTAL);
            
            // 设置菜单容器的背景为半透明黑色圆角矩形
            int menuCornerRadiusPx = dpToPx(MENU_CORNER_RADIUS_DP);
            int menuWidthPx = dpToPx(MENU_WIDTH_DP);
            int menuHeightPx = dpToPx(MENU_HEIGHT_DP);
            Bitmap menuBackground = createRoundedRectBitmap(menuWidthPx, menuHeightPx, menuCornerRadiusPx, 0x66000000);
            if (menuBackground != null) {
                menuContainer.setBackground(new android.graphics.drawable.BitmapDrawable(activity.getResources(), menuBackground));
            }
            
            // 设置菜单容器的内边距
            int padding = dpToPx(2);
            menuContainer.setPadding(padding, padding, padding, padding);
            
            // 创建菜单项
            String[] menuItems = {"Single Player", "Multi Player", "Options", "Account", "Shutdown"};
            String[] iconNames = {"single_player.png", "multi_player.png", "options.png", "Account.png", "shutdown.png"};

            for (int i = 0; i < menuItems.length; i++) {
                // 创建水平布局容器来放置图标和文字
                LinearLayout menuItemLayout = new LinearLayout(activity);
                menuItemLayout.setOrientation(LinearLayout.HORIZONTAL);
                menuItemLayout.setGravity(Gravity.CENTER_VERTICAL);
                
                // 创建图标
                ImageView menuIcon = new ImageView(activity);
                menuIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                
                // 加载并设置图标
                Bitmap iconBitmap = loadMenuIcon(iconNames[i]);
                if (iconBitmap != null) {
                    menuIcon.setImageBitmap(iconBitmap);
                    menuIcon.setColorFilter(0xFFF2BCA7); // 设置图标颜色与文字一致
                }
                
                // 创建文字
                TextView menuText = new TextView(activity);
                menuText.setText(menuItems[i]);
                menuText.setTextSize(MENU_TEXT_SIZE_SP);
                menuText.setTextColor(0xFFF2BCA7);
                menuText.setGravity(Gravity.CENTER_VERTICAL);
                menuText.setSingleLine(true);
                
                // 设置字体
                FontManager.setFont(menuText, "fonts/Icon2.ttf");
                
                // 设置图标布局参数
                int iconSizePx = dpToPx(ICON_SIZE_DP);
                LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(iconSizePx, iconSizePx);
                iconParams.gravity = Gravity.CENTER_VERTICAL;
                iconParams.rightMargin = dpToPx(4); // 图标和文字之间的间距
                
                // 设置文字布局参数
                LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, 
                    LinearLayout.LayoutParams.WRAP_CONTENT
                );
                textParams.gravity = Gravity.CENTER_VERTICAL;
                
                // 将图标和文字添加到水平布局
                menuItemLayout.addView(menuIcon, iconParams);
                menuItemLayout.addView(menuText, textParams);
                
                // 为Single Player添加点击事件
                if (menuItems[i].equals("Single Player")) {
                    menuItemLayout.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            // 执行翻转动画到Single Player页面
                            SinglePlayer.flipToSinglePlayerPage(activity, floatingContainer, menuContainer);
                        }
                    });
                }
                
                // 设置菜单项布局参数
                LinearLayout.LayoutParams menuItemParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, 
                    LinearLayout.LayoutParams.WRAP_CONTENT
                );
                menuItemParams.gravity = Gravity.CENTER_HORIZONTAL;
                menuItemParams.topMargin = dpToPx(MENU_ITEM_MARGIN_DP);
                menuItemParams.bottomMargin = dpToPx(MENU_ITEM_MARGIN_DP);
                
                menuContainer.addView(menuItemLayout, menuItemParams);
            }
            
            // 设置窗口参数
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

            // 设置菜单布局参数
            LinearLayout.LayoutParams menuParams = new LinearLayout.LayoutParams(
                menuWidthPx, 
                menuHeightPx
            );
            menuParams.gravity = Gravity.CENTER_HORIZONTAL;

            // 将菜单添加到容器
            floatingContainer.addView(menuContainer, menuParams);

            // 计算位置 - 居中显示
            mainwindowParams.gravity = Gravity.CENTER;
            mainwindowParams.x = 0;
            mainwindowParams.y = dpToPx(24);

            // 添加点击关闭功能
            floatingContainer.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    removeFloatingWindow();
                }
            });

            // 先设置透明度为0，然后开始渐显动画
            floatingContainer.setAlpha(0f);
            
            // 添加主悬浮窗
            windowManager.addView(floatingContainer, mainwindowParams);
            
            // 开始渐显动画
            startFadeInAnimation();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    /**
     * 开始渐显动画
     */
    private static void startFadeInAnimation() {
        if (floatingContainer == null) return;
        
        // 使用属性动画实现渐显
        floatingContainer.animate()
                .alpha(1f)
                .setDuration(FADE_IN_DURATION)
                .setListener(new android.animation.Animator.AnimatorListener() {
                    @Override
                    public void onAnimationStart(android.animation.Animator animation) {
                        // 动画开始
                    }
                    
                    @Override
                    public void onAnimationEnd(android.animation.Animator animation) {
                        // 动画结束，确保完全显示
                        if (floatingContainer != null) {
                            floatingContainer.setAlpha(1f);
                        }
                    }
                    
                    @Override
                    public void onAnimationCancel(android.animation.Animator animation) {
                        // 动画取消，确保完全显示
                        if (floatingContainer != null) {
                            floatingContainer.setAlpha(1f);
                        }
                    }
                    
                    @Override
                    public void onAnimationRepeat(android.animation.Animator animation) {}
                })
                .start();
    }
    
    public static void removeFloatingWindow() {
        if (windowManager != null) {
            try {
                if (floatingContainer != null) {
                    // 添加渐隐效果
                    floatingContainer.animate()
                            .alpha(0f)
                            .setDuration(500)
                            .withEndAction(new Runnable() {
                                @Override
                                public void run() {
                                    try {
                                        windowManager.removeView(floatingContainer);
                                        floatingContainer = null;
                                        menuContainer = null;
                                    } catch (Exception e) {
                                        e.printStackTrace();
                                    }
                                }
                            })
                            .start();
                }
            } catch (Exception e) {
                e.printStackTrace();
                // 如果动画出错，直接移除
                try {
                    if (floatingContainer != null) {
                        windowManager.removeView(floatingContainer);
                        floatingContainer = null;
                        menuContainer = null;
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            }
        }
    }
    
    private static void updateFloatingWindowPosition() {
        if (windowManager != null && floatingContainer != null) {
            windowManager.updateViewLayout(floatingContainer, mainwindowParams);
        }
    }

    // 创建圆角矩形位图
    private static Bitmap createRoundedRectBitmap(int width, int height, int cornerRadius, int color) {
        try {
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            Paint paint = new Paint();
            paint.setColor(color);
            paint.setAntiAlias(true);
            
            RectF rect = new RectF(0, 0, width, height);
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, paint);
            
            return bitmap;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
    
    // 加载菜单图标
    private static Bitmap loadMenuIcon(String iconName) {
        try {
            ClassLoader moduleClassLoader = MainMenu.class.getClassLoader();
            if (moduleClassLoader == null) {
                return null;
            }
            
            InputStream is = moduleClassLoader.getResourceAsStream("assets/png/" + iconName);
            if (is != null) {
                Bitmap originalBitmap = BitmapFactory.decodeStream(is);
                if (originalBitmap != null) {
                    int iconSizePx = dpToPx(ICON_SIZE_DP);
                    // 将图标缩放到指定大小
                    return Bitmap.createScaledBitmap(originalBitmap, iconSizePx, iconSizePx, true);
                }
            }
            
            return null;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
    
    public static int dpToPx(int dp) {
        if (activity == null) {
            throw new IllegalStateException("Activity is null. Please call setActivity() first.");
        }
        DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
        return (int) (dp * metrics.density);
    }
}