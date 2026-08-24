package com.example.xposedfloatingwindow;

import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.app.Activity;
import android.graphics.Color;
import android.util.TypedValue;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.HashMap;
import android.view.View;
import java.util.Set;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import java.util.LinkedHashMap;
import android.view.WindowManager;
import android.graphics.PixelFormat;
import android.content.Context;

public class Function2 implements LanguageChg.LanguageUpdateCallback {
    private static LinearLayout enabledFunctionsPanel;
    private static int dragAreaColor = 0xFF64B5F6;
    private static final int ANIM_DURATION = 200;
    private static Set<String> currentDisplayedFunctions = new HashSet<>();
    private static WindowManager windowManager;
    private static WindowManager.LayoutParams panelParams;
    private static Activity currentActivity;
    private static Map<String, Boolean> currentFunctionStates;
    private static Map<String, TextView> functionViewMap = new HashMap<>();

    static {
        // 注册语言更新回调
        LanguageChg.getInstance().registerUI(new Function2() {
            @Override
            public void updateAllFunctionTexts() {
                updateAllFunctionTextsInPanel();
            }
        });
    }

    // dp转px方法，除以3适应不同屏幕密度
    private static int dpToPx(Context context, float dp) {
        return (int) (TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 
                dp, 
                context.getResources().getDisplayMetrics()
        ) / 3);
    }

    public static void toggle(boolean enable, Activity activity, Map<String, Boolean> functionStates) {
        currentActivity = activity;
        currentFunctionStates = functionStates;
        
        if (windowManager == null) {
            windowManager = (WindowManager) activity.getSystemService(activity.WINDOW_SERVICE);
        }
        
        if (enable) {
            if (enabledFunctionsPanel == null) {
                enabledFunctionsPanel = new LinearLayout(activity);
                enabledFunctionsPanel.setOrientation(LinearLayout.VERTICAL);
                enabledFunctionsPanel.setBackgroundColor(Color.TRANSPARENT);
                
                // 使用dpToPx转换边距（除以3后）
                int topMargin = dpToPx(activity, 50);
                int rightMargin = dpToPx(activity, 20);
                
                // 创建WindowManager布局参数
                panelParams = new WindowManager.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | 
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS |
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN |
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                    PixelFormat.TRANSLUCENT
                );
                panelParams.gravity = Gravity.TOP | Gravity.END;
                panelParams.x = rightMargin; // 相当于rightMargin
                panelParams.y = topMargin; // 相当于topMargin
                
                windowManager.addView(enabledFunctionsPanel, panelParams);
            }
            
            updateFunctionsList(activity, functionStates);
        } else {
            if (enabledFunctionsPanel != null && enabledFunctionsPanel.getParent() != null) {
                windowManager.removeView(enabledFunctionsPanel);
                enabledFunctionsPanel = null;
                currentDisplayedFunctions.clear();
                functionViewMap.clear();
            }
        }
    }
    
    // 修改updateFunctionsList方法
    public static void updateFunctionsList(Activity activity, Map<String, Boolean> functionStates) {
        if (enabledFunctionsPanel == null) return;

        // 1. 获取当前启用的功能
        ArrayList<String> enabledFunctions = new ArrayList<>();
        for (Map.Entry<String, Boolean> entry : functionStates.entrySet()) {
            if (entry.getValue()) {
                enabledFunctions.add(entry.getKey());
            }
        }
        
        // 2. 按功能文本长度排序（多的排最上方）
        Collections.sort(enabledFunctions, new Comparator<String>() {
            @Override
            public int compare(String s1, String s2) {
                // 获取当前语言下的功能文本
                LanguageChg languageChg = LanguageChg.getInstance();
                String text1 = languageChg.getFunctionText(s1);
                String text2 = languageChg.getFunctionText(s2);
                
                // 按字符长度降序排序
                return Integer.compare(text2.length(), text1.length());
            }
        });

        // 3. 找出需要处理的功能
        Set<String> newFunctions = new HashSet<>(enabledFunctions);
        Set<String> toRemove = new HashSet<>(currentDisplayedFunctions);
        toRemove.removeAll(enabledFunctions);

        // 4. 执行移除动画
        executeRemoveAnimations(toRemove);

        // 5. 重建列表（使用post确保动画执行）
        enabledFunctionsPanel.postDelayed(() -> {
            enabledFunctionsPanel.removeAllViews();
            for (String functionName : enabledFunctions) {
                addOrUpdateFunctionItem(activity, functionName);
            }
        }, ANIM_DURATION);

        currentDisplayedFunctions = new HashSet<>(enabledFunctions);
    }
    
    // 新增方法：添加或更新功能项
    private static void addOrUpdateFunctionItem(Activity activity, String functionName) {
        TextView functionItem;
        
        if (functionViewMap.containsKey(functionName)) {
            // 更新现有项
            functionItem = functionViewMap.get(functionName);
            updateFunctionText(functionItem, functionName);
        } else {
            // 创建新项
            functionItem = createFunctionTextView(activity, functionName);
            functionViewMap.put(functionName, functionItem);
            
            // 初始状态：从右侧开始
            int initialOffset = dpToPx(activity, 100);
            functionItem.setAlpha(0f);
            functionItem.setTranslationX(initialOffset);
            
            // 动画：从右滑入
            functionItem.animate()
                .alpha(1f)
                .translationX(0)
                .setDuration(ANIM_DURATION)
                .start();
        }
        
        enabledFunctionsPanel.addView(functionItem);
    }
    
    // 更新功能项文本
    private static void updateFunctionText(TextView textView, String functionName) {
        if (textView == null) return;
        
        LanguageChg languageChg = LanguageChg.getInstance();
        String newText = languageChg.getFunctionText(functionName);
        textView.setText(newText);
    }
    
    // 新增方法：更新面板中所有功能项的文本
    private static void updateAllFunctionTextsInPanel() {
        if (enabledFunctionsPanel == null || currentActivity == null || currentFunctionStates == null) return;
        
        // 重新获取当前启用的功能并排序
        ArrayList<String> enabledFunctions = new ArrayList<>();
        for (Map.Entry<String, Boolean> entry : currentFunctionStates.entrySet()) {
            if (entry.getValue()) {
                enabledFunctions.add(entry.getKey());
            }
        }
        
        // 按新的文本长度重新排序
        Collections.sort(enabledFunctions, new Comparator<String>() {
            @Override
            public int compare(String s1, String s2) {
                LanguageChg languageChg = LanguageChg.getInstance();
                String text1 = languageChg.getFunctionText(s1);
                String text2 = languageChg.getFunctionText(s2);
                return Integer.compare(text2.length(), text1.length());
            }
        });
        
        // 清空面板并重新添加
        enabledFunctionsPanel.removeAllViews();
        for (String functionName : enabledFunctions) {
            addOrUpdateFunctionItem(currentActivity, functionName);
        }
    }

    // 新增专用方法处理移除动画
    private static void executeRemoveAnimations(Set<String> toRemove) {
        for (String functionName : toRemove) {
            View targetView = findViewByTag(functionName);
            if (targetView != null) {
                targetView.animate()
                    .alpha(0f)
                    .translationX(targetView.getWidth())
                    .setDuration(ANIM_DURATION)
                    .withEndAction(() -> {
                        if (targetView.getParent() != null) {
                            ((ViewGroup)targetView.getParent()).removeView(targetView);
                        }
                        functionViewMap.remove(functionName);
                    })
                    .start();
            }
        }
    }

    // 辅助方法：按tag查找视图
    private static View findViewByTag(String tag) {
        for (int i = 0; i < enabledFunctionsPanel.getChildCount(); i++) {
            View child = enabledFunctionsPanel.getChildAt(i);
            if (tag.equals(child.getTag())) {
                return child;
            }
        }
        return null;
    }
    
    private static TextView createFunctionTextView(Activity activity, String functionName) {
        TextView functionItem = new TextView(activity);
        
        // 使用LanguageChg获取当前语言的文本
        LanguageChg languageChg = LanguageChg.getInstance();
        String displayText = languageChg.getFunctionText(functionName);
        functionItem.setText(displayText);
        
        functionItem.setTextColor(dragAreaColor);
        functionItem.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        functionItem.setTypeface(null, Typeface.BOLD);
        
        // 使用dpToPx转换padding（除以3后）
        int horizontalPadding = dpToPx(activity, 10);
        functionItem.setPadding(horizontalPadding, 0, horizontalPadding, 0);
        
        functionItem.setGravity(Gravity.END);
        functionItem.setTag(functionName);
        
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.gravity = Gravity.END;
        
        // 使用dpToPx转换边距（除以3后）
        int bottomMargin = dpToPx(activity, 5);
        params.setMargins(0, 0, 0, bottomMargin);
        
        functionItem.setLayoutParams(params);
        
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x3364B5F6);
        
        // 使用dpToPx转换圆角半径（除以3后）
        bg.setCornerRadius(dpToPx(activity, 4));
        
        functionItem.setBackground(bg);
        functionItem.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        
        return functionItem;
    }
    
    @Override
    public void updateAllFunctionTexts() {
        // 实现LanguageUpdateCallback接口的方法
        if (enabledFunctionsPanel != null) {
            updateAllFunctionTextsInPanel();
        }
    }
}