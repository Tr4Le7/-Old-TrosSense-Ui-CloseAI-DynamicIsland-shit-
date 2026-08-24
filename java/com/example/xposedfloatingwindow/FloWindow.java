package com.example.xposedfloatingwindow;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import java.io.InputStream;

public class FloWindow {
    private static final int DRAG_THRESHOLD_DP = 5;
    
    private Activity activity;
    private WindowManager windowManager;
    private WindowManager.LayoutParams mainwindowParams;
    private ImageView floatingView;
    private TestUi testUi;
    private TestUi2 testUi2;
    private TestUi3 testUi3;
    private TestUi4 testUi4;
    private TestUi5 testUi5;
    private UISyncManager uisyncmanager;
    private TestUi6 testUi6;
    private Bitmap iconBitmap;
    
    private float lastTouchX, lastTouchY;
    private int lastViewX, lastViewY;
    private boolean isDragging = false;
    private boolean isClickEnabled = true;

    public FloWindow(Activity activity) {
        this.activity = activity;
        this.uisyncmanager =UISyncManager.getInstance();
        this.testUi5 = new TestUi5(activity);
        this.testUi4 = new TestUi4(activity);
        this.testUi3 = new TestUi3(activity);
        this.testUi2 = new TestUi2(activity);
 //       this.testUi = new TestUi(activity);
      //  this.testUi6 = new TestUi6(activity);
    }
    
    public TestUi getTestUi() {
        return testUi;
    }
    
    public TestUi2 getTestUi2() {
        return testUi2;
    }
    
    public TestUi3 getTestUi3() {
        return testUi3; 
    }
    
    public TestUi4 getTestUi4() {
        return testUi4;
    }
    
    public TestUi5 getTestUi5() {
        return testUi5;
    }
         
    public TestUi6 getTestUi6() {
        return testUi6;
    }  
    
    public void addFloatingWindow() {
        try {
            windowManager = (WindowManager) activity.getSystemService(Activity.WINDOW_SERVICE);
            int sizeInPx = dpToPx(40);
            int dragThresholdPx = dpToPx(DRAG_THRESHOLD_DP);

            // 创建主悬浮窗（显示图标）
            floatingView = new ImageView(activity);
            floatingView.setScaleType(ImageView.ScaleType.CENTER_CROP);

            Bitmap bitmap = loadBitmapFromModuleAssets();
            if (bitmap != null) {
                floatingView.setImageBitmap(getCircularBitmap(bitmap));
            } else {
                floatingView.setBackgroundColor(Color.parseColor("#6200EE"));
                floatingView.setImageResource(android.R.drawable.ic_menu_add);
            }

            // 设置窗口参数
            mainwindowParams = new WindowManager.LayoutParams(
                sizeInPx, sizeInPx,
                WindowManager.LayoutParams.TYPE_APPLICATION,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH |
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS |
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            );

            // 设置初始位置
            DisplayMetrics metrics = new DisplayMetrics();
            activity.getDisplay().getRealMetrics(metrics);
            
            int x = (metrics.widthPixels - sizeInPx) / 2;
            int y = (metrics.heightPixels - sizeInPx) / 2;
            
            mainwindowParams.x = x;
            mainwindowParams.y = y;
            mainwindowParams.gravity = Gravity.TOP | Gravity.START;

            // 设置触摸事件
            floatingView.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    switch (event.getAction()) {
                        case MotionEvent.ACTION_DOWN:
                            lastTouchX = event.getRawX();
                            lastTouchY = event.getRawY();
                            lastViewX = mainwindowParams.x;
                            lastViewY = mainwindowParams.y;
                            isDragging = false;
                            break;

                        case MotionEvent.ACTION_MOVE:
                            float dx = event.getRawX() - lastTouchX;
                            float dy = event.getRawY() - lastTouchY;
                            float distance = (float) Math.sqrt(dx * dx + dy * dy);
                            
                            if (distance > dragThresholdPx) {
                                isDragging = true;
                                mainwindowParams.x = (int) (lastViewX + dx);
                                mainwindowParams.y = (int) (lastViewY + dy);
                                updateFloatingWindowPosition();
                            }
                            break;

                        case MotionEvent.ACTION_UP:
                        case MotionEvent.ACTION_CANCEL:
                            if (!isDragging && isClickEnabled) {
                                handleClick();
                            }
                            isDragging = false;
                            break;
                    }
                    return true;
                }
            });

            // 添加主悬浮窗
            windowManager.addView(floatingView, mainwindowParams);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    public void removeFloatingWindow() {
        if (windowManager != null) {
            try {
                if (floatingView != null) {
                    windowManager.removeView(floatingView);
                    floatingView = null;
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
    
    private void handleClick() {
        isClickEnabled = false;
    //    testUi5.toggleVisibility();
  //      testUi4.toggleVisibility();
   //     testUi3.toggleVisibility();
    //    testUi2.toggleVisibility();
    //    uisyncmanager.toggleAll();
        uisyncmanager.toggleAll();
      //  testUi.toggleVisibility();
  //      testUi6.toggleVisibility();
        
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            isClickEnabled = true;
        }, 80);
    }
    
    private void updateFloatingWindowPosition() {
        if (windowManager != null && floatingView != null) {
            windowManager.updateViewLayout(floatingView, mainwindowParams);
        }
    }
    
    public void setIconBitmap(Bitmap bitmap) {
    this.iconBitmap = bitmap;
}

// 修改 loadBitmapFromModuleAssets 方法
private Bitmap loadBitmapFromModuleAssets() {
    // 优先使用通过setIconBitmap设置的图片
    if (iconBitmap != null) {
        return iconBitmap;
    }
    
    // 如果没有设置，则尝试从assets加载
    try {
        ClassLoader moduleClassLoader = this.getClass().getClassLoader();
        if (moduleClassLoader == null) {
            return null;
        }
        
        InputStream is = moduleClassLoader.getResourceAsStream("assets/png/icon.png");
        if (is != null) {
            return BitmapFactory.decodeStream(is);
        }
        
        return null;
    } catch (Exception e) {
        e.printStackTrace();
        return null;
    }
}

    private Bitmap getCircularBitmap(Bitmap bitmap) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int radius = Math.min(width, height) / 2;
        
        Bitmap output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(output);
        
        final android.graphics.Paint paint = new android.graphics.Paint();
        paint.setAntiAlias(true);
        canvas.drawARGB(0, 0, 0, 0);
        canvas.drawCircle(width / 2, height / 2, radius, paint);
        paint.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(bitmap, 0, 0, paint);
        
        return output;
    }

    private int dpToPx(int dp) {
        DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
        return (int) (dp * metrics.density);
    }
}