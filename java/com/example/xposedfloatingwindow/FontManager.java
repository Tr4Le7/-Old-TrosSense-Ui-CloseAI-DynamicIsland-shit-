// FontManager.java
package com.example.xposedfloatingwindow;

import android.content.Context;
import android.graphics.Typeface;
import android.util.Log;
import java.util.HashMap;
import java.util.Map;

public class FontManager {
    private static final Map<String, Typeface> FONT_CACHE = new HashMap<>();
    private static Context moduleContext;
    
    // 初始化模块上下文
    public static void init(Context context) {
        moduleContext = context;
    }
    
    // 获取模块上下文
    public static Context getModuleContext() {
        return moduleContext;
    }
    
    public static Typeface getFont(String fontPath) {
        if (moduleContext == null) {
            Log.e("FontManager", "模块上下文未初始化");
            return Typeface.DEFAULT;
        }
        
        if (FONT_CACHE.containsKey(fontPath)) {
            return FONT_CACHE.get(fontPath);
        }
        
        try {
            Typeface typeface = Typeface.createFromAsset(moduleContext.getAssets(), fontPath);
            FONT_CACHE.put(fontPath, typeface);
            Log.d("FontManager", "字体加载成功: " + fontPath);
            return typeface;
        } catch (Exception e) {
            Log.e("FontManager", "加载字体失败: " + fontPath + ", 错误: " + e.getMessage());
            return Typeface.DEFAULT;
        }
    }
    
    // 便捷方法
    public static void setFont(android.widget.TextView textView, String fontPath) {
        Typeface typeface = getFont(fontPath);
        textView.setTypeface(typeface);
    }
    
    // 检查字体是否可用
    public static boolean isFontAvailable(String fontPath) {
        try {
            if (moduleContext == null) return false;
            moduleContext.getAssets().open(fontPath).close();
            return true;
        } catch (Exception e) {
            Log.e("FontManager", "字体文件不存在: " + fontPath);
            return false;
        }
    }
}