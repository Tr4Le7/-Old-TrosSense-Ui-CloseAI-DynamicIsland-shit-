package com.example.xposedfloatingwindow.Menu;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.example.xposedfloatingwindow.FontManager;

public class SinglePlayer {
    private static final int SINGLE_PLAYER_WIDTH_DP = 180;
    private static final int SINGLE_PLAYER_HEIGHT_DP = 160;
    private static final int SINGLE_PLAYER_CORNER_RADIUS_DP = 15;
    private static final int ANIMATION_DURATION = 500;
    
    private static LinearLayout singlePlayerContainer;
    private static ValueAnimator currentAnimator;

    public static void flipToSinglePlayerPage(Activity activity, LinearLayout floatingContainer, LinearLayout menuContainer) {
        if (activity == null || floatingContainer == null || menuContainer == null) {
            return;
        }

        try {
            // 取消当前正在进行的动画
            if (currentAnimator != null && currentAnimator.isRunning()) {
                currentAnimator.cancel();
            }

            // 计算SinglePlayer容器的尺寸
            int widthPx = MainMenu.dpToPx(SINGLE_PLAYER_WIDTH_DP);
            int heightPx = MainMenu.dpToPx(SINGLE_PLAYER_HEIGHT_DP);
            
            // 创建Single Player页面容器
            singlePlayerContainer = new LinearLayout(activity);
            singlePlayerContainer.setOrientation(LinearLayout.VERTICAL);
            singlePlayerContainer.setGravity(Gravity.CENTER);
            
            // 设置Single Player页面的背景为更大的半透明黑色圆角矩形
            int cornerRadiusPx = MainMenu.dpToPx(SINGLE_PLAYER_CORNER_RADIUS_DP);
            Bitmap background = createRoundedRectBitmap(widthPx, heightPx, cornerRadiusPx, 0x88000000);
            if (background != null) {
                singlePlayerContainer.setBackground(new android.graphics.drawable.BitmapDrawable(activity.getResources(), background));
            }
            
            // 设置内边距
            int padding = MainMenu.dpToPx(10);
            singlePlayerContainer.setPadding(padding, padding, padding, padding);
            
            // 添加标题
            TextView titleText = new TextView(activity);
            titleText.setText("Single Player");
            titleText.setTextSize(12);
            titleText.setTextColor(0xFFF2BCA7);
            titleText.setGravity(Gravity.CENTER);
            FontManager.setFont(titleText, "fonts/Icon2.ttf");
            
            // 添加返回按钮
            TextView backButton = new TextView(activity);
            backButton.setText("← Back");
            backButton.setTextSize(10);
            backButton.setTextColor(0xFFF2BCA7);
            backButton.setGravity(Gravity.CENTER);
            FontManager.setFont(backButton, "fonts/Icon2.ttf");
            
            // 设置返回按钮点击事件
            backButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    flipBackToMainMenu(floatingContainer, menuContainer);
                }
            });
            
            // 创建布局参数
            LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );
            titleParams.gravity = Gravity.CENTER;
            titleParams.bottomMargin = MainMenu.dpToPx(20);
            
            LinearLayout.LayoutParams backParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );
            backParams.gravity = Gravity.CENTER;
            backParams.topMargin = MainMenu.dpToPx(20);
            
            // 添加到容器
            singlePlayerContainer.addView(titleText, titleParams);
            singlePlayerContainer.addView(backButton, backParams);
            
            // 使用精确的布局参数，确保居中
            FrameLayout.LayoutParams singlePlayerParams = new FrameLayout.LayoutParams(
                widthPx,
                heightPx
            );
            singlePlayerParams.gravity = Gravity.CENTER;
            
            // 将Single Player容器添加到浮动容器中（初始不可见）
            singlePlayerContainer.setVisibility(View.INVISIBLE);
            floatingContainer.addView(singlePlayerContainer, singlePlayerParams);
            
            // 强制布局更新
            floatingContainer.post(new Runnable() {
                @Override
                public void run() {
                    // 确保位置正确后开始动画
                    startFlipWithValueAnimator(menuContainer, singlePlayerContainer, true);
                }
            });
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    /**
     * 使用ValueAnimator实现翻转动画
     * @param fromView 起始视图
     * @param toView 目标视图
     * @param forward 是否是正向动画（MainMenu -> SinglePlayer）
     */
    private static void startFlipWithValueAnimator(final View fromView, final View toView, final boolean forward) {
        // 创建ValueAnimator，从0到180度（或从180到0度）
        currentAnimator = ValueAnimator.ofFloat(0f, 180f);
        currentAnimator.setDuration(ANIMATION_DURATION);
        currentAnimator.setInterpolator(new DecelerateInterpolator());
        
        // 保存原始位置和尺寸，确保动画过程中位置不变
        final int originalWidth = fromView.getWidth();
        final int originalHeight = fromView.getHeight();
        final int[] fromLocation = new int[2];
        final int[] toLocation = new int[2];
        fromView.getLocationInWindow(fromLocation);
        
        currentAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                float value = (float) animation.getAnimatedValue();
                
                // 根据动画进度设置旋转角度
                if (forward) {
                    // 正向动画：MainMenu -> SinglePlayer
                    if (value <= 90f) {
                        // 前半段：MainMenu从0度旋转到90度
                        fromView.setRotationY(value);
                        fromView.setAlpha(1f - (value / 90f)); // 逐渐消失
                    } else {
                        // 后半段：SinglePlayer从90度旋转到0度
                        if (toView.getVisibility() != View.VISIBLE) {
                            toView.setVisibility(View.VISIBLE);
                            toView.setRotationY(90f); // 初始设置为90度
                        }
                        float singlePlayerValue = 90f - (value - 90f);
                        toView.setRotationY(singlePlayerValue);
                        toView.setAlpha((value - 90f) / 90f); // 逐渐显示
                    }
                } else {
                    // 反向动画：SinglePlayer -> MainMenu
                    if (value <= 90f) {
                        // 前半段：SinglePlayer从0度旋转到90度
                        toView.setRotationY(value);
                        toView.setAlpha(1f - (value / 90f)); // 逐渐消失
                    } else {
                        // 后半段：MainMenu从90度旋转到0度
                        if (fromView.getVisibility() != View.VISIBLE) {
                            fromView.setVisibility(View.VISIBLE);
                            fromView.setRotationY(90f); // 初始设置为90度
                        }
                        float mainMenuValue = 90f - (value - 90f);
                        fromView.setRotationY(mainMenuValue);
                        fromView.setAlpha((value - 90f) / 90f); // 逐渐显示
                    }
                }
            }
        });
        
        currentAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationStart(Animator animation) {
                // 设置初始状态
                if (forward) {
                    fromView.setRotationY(0f);
                    fromView.setAlpha(1f);
                    // 确保toView在相同位置
                    if (toView.getLayoutParams() instanceof FrameLayout.LayoutParams) {
                        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) toView.getLayoutParams();
                        params.width = originalWidth;
                        params.height = originalHeight;
                        params.gravity = Gravity.CENTER;
                        toView.setLayoutParams(params);
                    }
                } else {
                    toView.setRotationY(0f);
                    toView.setAlpha(1f);
                    // 确保fromView在相同位置
                    if (fromView.getLayoutParams() instanceof FrameLayout.LayoutParams) {
                        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) fromView.getLayoutParams();
                        params.width = originalWidth;
                        params.height = originalHeight;
                        params.gravity = Gravity.CENTER;
                        fromView.setLayoutParams(params);
                    }
                }
            }
            
            @Override
            public void onAnimationEnd(Animator animation) {
                // 动画结束后的清理工作
                if (forward) {
                    fromView.setVisibility(View.INVISIBLE);
                    fromView.setRotationY(0f);
                    fromView.setAlpha(1f);
                    toView.setRotationY(0f);
                    toView.setAlpha(1f);
                } else {
                    toView.setVisibility(View.INVISIBLE);
                    toView.setRotationY(0f);
                    toView.setAlpha(1f);
                    fromView.setRotationY(0f);
                    fromView.setAlpha(1f);
                }
                currentAnimator = null;
            }
            
            @Override
            public void onAnimationCancel(Animator animation) {
                // 动画取消时的清理工作
                fromView.setRotationY(0f);
                fromView.setAlpha(1f);
                toView.setRotationY(0f);
                toView.setAlpha(1f);
                currentAnimator = null;
            }
        });
        
        currentAnimator.start();
    }
    
    /**
     * 翻转回MainMenu
     */
    private static void flipBackToMainMenu(final LinearLayout floatingContainer, final LinearLayout menuContainer) {
        if (floatingContainer == null || menuContainer == null || singlePlayerContainer == null) {
            return;
        }
        
        try {
            // 取消当前正在进行的动画
            if (currentAnimator != null && currentAnimator.isRunning()) {
                currentAnimator.cancel();
            }
            
            // 使用ValueAnimator实现反向翻转动画
            startFlipWithValueAnimator(menuContainer, singlePlayerContainer, false);
            
            // 动画结束后移除SinglePlayer容器
            new android.os.Handler().postDelayed(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (singlePlayerContainer != null) {
                            floatingContainer.removeView(singlePlayerContainer);
                            singlePlayerContainer = null;
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
            }, ANIMATION_DURATION);
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    /**
     * 创建圆角矩形位图
     */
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
}