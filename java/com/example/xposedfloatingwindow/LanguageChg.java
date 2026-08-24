package com.example.xposedfloatingwindow;

import android.content.Context;
import android.widget.TextView;
import java.util.HashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;

public class LanguageChg {
    private static LanguageChg instance;
    private final Map<String, String[]> textMap;       // TestUi6 的文本映射
    private final Map<String, String[]> textMapUi2;    // TestUi2 的文本映射
    private final Map<String, String[]> textMapUi3;    // TestUi3 的文本映射
    private final Map<String, String[]> textMapUi4;    // TestUi4 的文本映射
    private final Map<String, String[]> textMapUi5;    // TestUi5 的文本映射
    private final Map<String, String[]> textMapUi;     // TestUi 的文本映射
    private boolean isChinese = false;
    
    // 功能项名称与索引映射
    private final Map<String, Integer> functionIndexMap;       // TestUi6 的功能索引
    private final Map<String, Integer> functionIndexMapUi2;    // TestUi2 的功能索引
    private final Map<String, Integer> functionIndexMapUi3;    // TestUi3 的功能索引
    private final Map<String, Integer> functionIndexMapUi4;    // TestUi4 的功能索引
    private final Map<String, Integer> functionIndexMapUi5;    // TestUi5 的功能索引
    private final Map<String, Integer> functionIndexMapUi;     // TestUi 的功能索引
    
    // UI实例列表，用于全局更新
    private static final List<LanguageUpdateCallback> uiInstances = new ArrayList<>();

    // 回调接口，让UI实现此接口以便接收更新通知
    public interface LanguageUpdateCallback {
        void updateAllFunctionTexts();
    }

    private LanguageChg() {
        // 初始化文本映射
        textMap = new HashMap<>();
        textMapUi2 = new HashMap<>();
        textMapUi3 = new HashMap<>();
        textMapUi4 = new HashMap<>();
        textMapUi5 = new HashMap<>();
        textMapUi = new HashMap<>();
        
        // 初始化功能索引映射
        functionIndexMap = new HashMap<>();
        functionIndexMapUi2 = new HashMap<>();
        functionIndexMapUi3 = new HashMap<>();
        functionIndexMapUi4 = new HashMap<>();
        functionIndexMapUi5 = new HashMap<>();
        functionIndexMapUi = new HashMap<>();
        
        // 初始化所有文本映射
        initTextMap();              // TestUi6
        initUi2TextMap();           // TestUi2
        initUi3TextMap();           // TestUi3
        initUi4TextMap();           // TestUi4
        initUi5TextMap();           // TestUi5
        initUiTextMap();            // TestUi
        
        // 初始化所有功能索引
        initFunctionIndexMap();     // TestUi6
        initUi2FunctionIndexMap();  // TestUi2
        initUi3FunctionIndexMap();  // TestUi3
        initUi4FunctionIndexMap();  // TestUi4
        initUi5FunctionIndexMap();  // TestUi5
        initUiFunctionIndexMap();   // TestUi
    }

    public static LanguageChg getInstance() {
        if (instance == null) {
            instance = new LanguageChg();
        }
        return instance;
    }

    // ================== TestUi6 ==================
    private void initTextMap() {
        // TestUi6的英文文本
        String[] english = {
            "AutoClip",
            "ChestAura", 
            "ChestStealer",
            "FastPlace",
            "Gapple",
            "InvManager",
            "RemoteShop",
            "Scaffold",
            "Timer"
        };

        // TestUi6的中文文本
        String[] chinese = {
            "自动工具",
            "自动拿箱子",
            "拿箱子",
            "快速破坏",
            "自动吃金苹果",
            "物品整理",
            "远程商店",
            "自动铺路",
            "变速"
        };

        textMap.put("en", english);
        textMap.put("zh", chinese);
    }
    
    private void initFunctionIndexMap() {
        String[] functions = {"AutoClip", "ChestAura", "ChestStealer", "FastPlace", "Gapple", 
                             "InvManager", "RemoteShop", "Scaffold", "Timer"};
        for (int i = 0; i < functions.length; i++) {
            functionIndexMap.put(functions[i], i);
        }
    }

    // ================== TestUi2 ==================
    private void initUi2TextMap() {
        // TestUi2 的英文文本
        String[] englishUi2 = {
            "AirStuck",
            "AntiVoid",
            "AutoTool",
            "GodMode",
            "InvMove",
            "NoFall",
            "NoHurtCam",
            "NoJumpDelay",
            "NoRotateSet",
            "NoSlow"
        };

        // TestUi2 的中文文本
        String[] chineseUi2 = {
            "空中停留",
            "反虚空",
            "自动工具",
            "上帝模式",
            "自动整理",
            "无摔落伤害",
            "无受击抖动",
            "无跳跃延迟",
            "无转头重置",
            "无减速"
        };

        textMapUi2.put("en", englishUi2);
        textMapUi2.put("zh", chineseUi2);
    }
    
    private void initUi2FunctionIndexMap() {
        String[] functionsUi2 = {
            "AirStuck", "AntiVoid", "AutoTool", "GodMode", "InvMove",
            "NoFall", "NoHurtCam", "NoJumpDelay", "NoRotateSet", "NoSlow"
        };
        for (int i = 0; i < functionsUi2.length; i++) {
            functionIndexMapUi2.put(functionsUi2[i], i);
        }
    }

    // ================== TestUi3 ==================
    private void initUi3TextMap() {
        // TestUi3的英文文本
        String[] englishUi3 = {
            "AntiKick",
            "Fucker",
            "Chinese",
            "InstanceBreak"
        };

        // TestUi3的中文文本
        String[] chineseUi3 = {
            "防踢",
            "自动挖床",
            "中文模式",
            "快速破坏"
        };

        textMapUi3.put("en", englishUi3);
        textMapUi3.put("zh", chineseUi3);
    }
    
    private void initUi3FunctionIndexMap() {
        String[] functionsUi3 = {"AntiKick", "Fucker", "Chinese", "InstanceBreak"};
        for (int i = 0; i < functionsUi3.length; i++) {
            functionIndexMapUi3.put(functionsUi3[i], i);
        }
    }

    // ================== TestUi4 ==================
    private void initUi4TextMap() {
        // TestUi4 的英文文本
        String[] englishUi4 = {
            "AirJump",
            "Fly",
            "KeepSprint",
            "MoveBypass",
            "NoWeb",
            "SafeWalk",
            "Speed",
            "Spider",
            "TargetStrafe"
        };

        // TestUi4 的中文文本
        String[] chineseUi4 = {
            "踏空",
            "飞行",
            "自动疾跑",
            "绕过花雨庭移动限制",
            "蜘蛛网无减速",
            "安全行走",
            "加速",
            "爬墙",
            "自动环绕"
        };

        textMapUi4.put("en", englishUi4);
        textMapUi4.put("zh", chineseUi4);
    }
    
    private void initUi4FunctionIndexMap() {
        String[] functionsUi4 = {
            "AirJump", "Fly", "KeepSprint", "MoveBypass", "NoWeb",
            "SafeWalk", "Speed", "Spider", "TargetStrafe"
        };
        for (int i = 0; i < functionsUi4.length; i++) {
            functionIndexMapUi4.put(functionsUi4[i], i);
        }
    }

    // ================== TestUi5 ==================
    private void initUi5TextMap() {
        // TestUi5 的英文文本
        String[] englishUi5 = {
            "AimBot",
            "AutoClicker", 
            "HitBox",
            "KillAura",
            "Reach",
            "Team",
            "Velocity",
            "InfiniteAura",
            "AntiBot"
        };

        // TestUi5 的中文文本
        String[] chineseUi5 = {
            "自瞄",
            "自动点击",
            "碰撞箱",
            "杀戮光环",
            "长臂猿",
            "团队",
            "反击退",
            "百米大刀",
            "反假人"
        };

        textMapUi5.put("en", englishUi5);
        textMapUi5.put("zh", chineseUi5);
    }
    
    private void initUi5FunctionIndexMap() {
        String[] functionsUi5 = {
            "AimBot", "AutoClicker", "HitBox", "KillAura", "Reach",
            "Team", "Velocity", "InfiniteAura", "AntiBot"
        };
        for (int i = 0; i < functionsUi5.length; i++) {
            functionIndexMapUi5.put(functionsUi5[i], i);
        }
    }

    // ================== TestUi ==================
    private void initUiTextMap() {
        // TestUi 的英文文本
        String[] englishUi = {
            "HudEditor",
            "Animations",
            "2DESP",
            "HitParticles",
            "ItemPhysics",
            "DvdWaterMark",
            "JumpCircle",
            "ArrayList",
            "Notification",
            "Particles",
            "RangeESP",
            "TargetESP",
            "TargetHUD",
            "Trail"
        };

        // TestUi 的中文文本
        String[] chineseUi = {
            "界面编辑",
            "防砍动画",
            "人物透视",
            "击打粒子",
            "物理掉落",
            "DVD水印",
            "跳跃特效",
            "功能列表",
            "功能提示",
            "空中粒子",
            "绘制攻击距离",
            "目标绘制",
            "击打显示",
            "拖尾"
        };

        textMapUi.put("en", englishUi);
        textMapUi.put("zh", chineseUi);
    }
    
    private void initUiFunctionIndexMap() {
        String[] functionsUi = {
            "HudEditor", "Animations", "2DESP", "HitParticles", "ItemPhysics",
            "DvdWaterMark", "JumpCircle", "ArrayList", "Notification", "Particles",
            "RangeESP", "TargetESP", "TargetHUD", "Trail"
        };
        for (int i = 0; i < functionsUi.length; i++) {
            functionIndexMapUi.put(functionsUi[i], i);
        }
    }

    /**
     * 切换语言并通知所有UI更新
     * @param isChinese 是否切换到中文
     */
    public void switchLanguage(boolean isChinese) {
        this.isChinese = isChinese;
        // 通知所有UI实例更新
        notifyAllUIs();
    }

    /**
     * 获取当前语言设置
     * @return true=中文，false=英文
     */
    public boolean isChinese() {
        return isChinese;
    }

    /**
     * 获取功能项文本
     * @param functionName 功能项名称（如"HudEditor"）
     * @return 当前语言对应的文本
     */
    public String getFunctionText(String functionName) {
        // 按优先级顺序检查各UI的功能索引
        // 1. 检查 TestUi6
        Integer index = functionIndexMap.get(functionName);
        if (index != null) {
            String[] texts = isChinese ? textMap.get("zh") : textMap.get("en");
            if (texts != null && index >= 0 && index < texts.length) {
                return texts[index];
            }
        }
        
        // 2. 检查 TestUi2
        Integer indexUi2 = functionIndexMapUi2.get(functionName);
        if (indexUi2 != null) {
            String[] texts = isChinese ? textMapUi2.get("zh") : textMapUi2.get("en");
            if (texts != null && indexUi2 >= 0 && indexUi2 < texts.length) {
                return texts[indexUi2];
            }
        }
        
        // 3. 检查 TestUi3
        Integer indexUi3 = functionIndexMapUi3.get(functionName);
        if (indexUi3 != null) {
            String[] texts = isChinese ? textMapUi3.get("zh") : textMapUi3.get("en");
            if (texts != null && indexUi3 >= 0 && indexUi3 < texts.length) {
                return texts[indexUi3];
            }
        }
        
        // 4. 检查 TestUi4
        Integer indexUi4 = functionIndexMapUi4.get(functionName);
        if (indexUi4 != null) {
            String[] texts = isChinese ? textMapUi4.get("zh") : textMapUi4.get("en");
            if (texts != null && indexUi4 >= 0 && indexUi4 < texts.length) {
                return texts[indexUi4];
            }
        }
        
        // 5. 检查 TestUi5
        Integer indexUi5 = functionIndexMapUi5.get(functionName);
        if (indexUi5 != null) {
            String[] texts = isChinese ? textMapUi5.get("zh") : textMapUi5.get("en");
            if (texts != null && indexUi5 >= 0 && indexUi5 < texts.length) {
                return texts[indexUi5];
            }
        }
        
        // 6. 检查 TestUi
        Integer indexUi = functionIndexMapUi.get(functionName);
        if (indexUi != null) {
            String[] texts = isChinese ? textMapUi.get("zh") : textMapUi.get("en");
            if (texts != null && indexUi >= 0 && indexUi < texts.length) {
                return texts[indexUi];
            }
        }
        
        return functionName; // 如果找不到，返回原名称
    }

    // ================== 获取各UI功能文本的辅助方法 ==================
    
    /**
     * 获取 TestUi6 功能项文本（通过索引）
     * @param index 功能项索引（0-8）
     * @return 当前语言对应的文本
     */
    public String getUi6FunctionText(int index) {
        String[] texts = isChinese ? textMap.get("zh") : textMap.get("en");
        if (texts != null && index >= 0 && index < texts.length) {
            return texts[index];
        }
        return "";
    }
    
    /**
     * 获取 TestUi2 功能项文本（通过索引）
     * @param index 功能项索引（0-9）
     * @return 当前语言对应的文本
     */
    public String getUi2FunctionText(int index) {
        String[] texts = isChinese ? textMapUi2.get("zh") : textMapUi2.get("en");
        if (texts != null && index >= 0 && index < texts.length) {
            return texts[index];
        }
        return "";
    }
    
    /**
     * 获取 TestUi3 功能项文本（通过索引）
     * @param index 功能项索引（0-3）
     * @return 当前语言对应的文本
     */
    public String getUi3FunctionText(int index) {
        String[] texts = isChinese ? textMapUi3.get("zh") : textMapUi3.get("en");
        if (texts != null && index >= 0 && index < texts.length) {
            return texts[index];
        }
        return "";
    }
    
    /**
     * 获取 TestUi4 功能项文本（通过索引）
     * @param index 功能项索引（0-8）
     * @return 当前语言对应的文本
     */
    public String getUi4FunctionText(int index) {
        String[] texts = isChinese ? textMapUi4.get("zh") : textMapUi4.get("en");
        if (texts != null && index >= 0 && index < texts.length) {
            return texts[index];
        }
        return "";
    }
    
    /**
     * 获取 TestUi5 功能项文本（通过索引）
     * @param index 功能项索引（0-8）
     * @return 当前语言对应的文本
     */
    public String getUi5FunctionText(int index) {
        String[] texts = isChinese ? textMapUi5.get("zh") : textMapUi5.get("en");
        if (texts != null && index >= 0 && index < texts.length) {
            return texts[index];
        }
        return "";
    }
    
    /**
     * 获取 TestUi 功能项文本（通过索引）
     * @param index 功能项索引（0-13）
     * @return 当前语言对应的文本
     */
    public String getUiFunctionText(int index) {
        String[] texts = isChinese ? textMapUi.get("zh") : textMapUi.get("en");
        if (texts != null && index >= 0 && index < texts.length) {
            return texts[index];
        }
        return "";
    }

    // ================== 获取所有功能文本数组的方法 ==================
    
    /**
     * 获取 TestUi6 所有功能项的文本数组
     * @return 当前语言对应的文本数组
     */
    public String[] getAllUi6FunctionTexts() {
        return isChinese ? textMap.get("zh") : textMap.get("en");
    }
    
    /**
     * 获取 TestUi2 所有功能项的文本数组
     * @return 当前语言对应的文本数组
     */
    public String[] getAllUi2FunctionTexts() {
        return isChinese ? textMapUi2.get("zh") : textMapUi2.get("en");
    }
    
    /**
     * 获取 TestUi3 所有功能项的文本数组
     * @return 当前语言对应的文本数组
     */
    public String[] getAllUi3FunctionTexts() {
        return isChinese ? textMapUi3.get("zh") : textMapUi3.get("en");
    }
    
    /**
     * 获取 TestUi4 所有功能项的文本数组
     * @return 当前语言对应的文本数组
     */
    public String[] getAllUi4FunctionTexts() {
        return isChinese ? textMapUi4.get("zh") : textMapUi4.get("en");
    }
    
    /**
     * 获取 TestUi5 所有功能项的文本数组
     * @return 当前语言对应的文本数组
     */
    public String[] getAllUi5FunctionTexts() {
        return isChinese ? textMapUi5.get("zh") : textMapUi5.get("en");
    }
    
    /**
     * 获取 TestUi 所有功能项的文本数组
     * @return 当前语言对应的文本数组
     */
    public String[] getAllUiFunctionTexts() {
        return isChinese ? textMapUi.get("zh") : textMapUi.get("en");
    }

    // ================== UI实例管理方法 ==================

    /**
     * 注册UI实例，用于接收语言更新通知
     * @param ui UI实例
     */
    public static void registerUI(LanguageUpdateCallback ui) {
        if (ui != null && !uiInstances.contains(ui)) {
            uiInstances.add(ui);
        }
    }

    /**
     * 注销UI实例
     * @param ui UI实例
     */
    public static void unregisterUI(LanguageUpdateCallback ui) {
        uiInstances.remove(ui);
    }

    /**
     * 通知所有UI实例更新文本
     */
    private void notifyAllUIs() {
        for (LanguageUpdateCallback ui : uiInstances) {
            if (ui != null) {
                ui.updateAllFunctionTexts();
            }
        }
    }

    /**
     * 更新TextView的文本
     * @param textView 要更新的TextView
     * @param functionName 功能名称（英文）
     */
    public void updateTextView(TextView textView, String functionName) {
        if (textView == null) return;
        
        String newText = getFunctionText(functionName);
        textView.setText(newText);
    }
}