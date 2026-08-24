package com.example.xposedfloatingwindow;

import android.util.Log;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;

/**
 * 功能状态管理中间类
 * 统一管理所有功能的启用状态
 */
public class FunctionState {
    private static final String TAG = "KtoT";
    
    // 功能状态存储
    private static HashMap<String, Boolean> functionStates = new HashMap<>();
    
    // 状态变化监听器
    private static Set<FunctionStateListener> listeners = new HashSet<>();
    
    // Keybind相关状态监听器
    private static Set<KeybindStateListener> keybindListeners = new HashSet<>();
    
    // 功能名称常量
    public static final String FUNCTION_DVD_WATERMARK = "DvdWaterMark";
    public static final String FUNCTION_ARRAY_LIST = "ArrayList";
    public static final String FUNCTION_NOTIFICATION = "Notification";
    public static final String FUNCTION_HUD_EDITOR = "HudEditor";
    public static final String FUNCTION_ANIMATIONS = "Animations";
    public static final String FUNCTION_2D_ESP = "2DESP";
    public static final String FUNCTION_HIT_PARTICLES = "HitParticles";
    public static final String FUNCTION_ITEM_PHYSICS = "ItemPhysics";
    public static final String FUNCTION_JUMP_CIRCLE = "JumpCircle";
    public static final String FUNCTION_PARTICLES = "Particles";
    public static final String FUNCTION_RANGE_ESP = "RangeESP";
    public static final String FUNCTION_TARGET_ESP = "TargetESP";
    public static final String FUNCTION_TARGET_HUD = "TargetHUD";
    public static final String FUNCTION_TRAIL = "Trail";
    
    static {
        // 初始化所有功能状态
        functionStates.put(FUNCTION_DVD_WATERMARK, false);
        functionStates.put(FUNCTION_ARRAY_LIST, false);
        functionStates.put(FUNCTION_NOTIFICATION, true);
        functionStates.put(FUNCTION_HUD_EDITOR, false);
        functionStates.put(FUNCTION_ANIMATIONS, false);
        functionStates.put(FUNCTION_2D_ESP, false);
        functionStates.put(FUNCTION_HIT_PARTICLES, false);
        functionStates.put(FUNCTION_ITEM_PHYSICS, false);
        functionStates.put(FUNCTION_JUMP_CIRCLE, false);
        functionStates.put(FUNCTION_PARTICLES, false);
        functionStates.put(FUNCTION_RANGE_ESP, false);
        functionStates.put(FUNCTION_TARGET_ESP, false);
        functionStates.put(FUNCTION_TARGET_HUD, false);
        functionStates.put(FUNCTION_TRAIL, false);
    }
    
    /**
     * 设置功能状态
     */
    public static void setFunctionState(String functionName, boolean enabled) {
        Boolean oldState = functionStates.get(functionName);
        functionStates.put(functionName, enabled);
        Log.d(TAG, "功能状态设置: " + functionName + " -> " + enabled);
        
        // 如果状态发生变化，通知监听器
        if (oldState == null || oldState != enabled) {
            notifyStateChanged(functionName, enabled);
            
            // 通知所有Keybind监听器特定功能的状态变化
            notifyKeybindStateChanged(functionName, enabled);
        }
    }
    
    /**
     * 获取功能状态
     */
    public static boolean getFunctionState(String functionName) {
        Boolean state = functionStates.get(functionName);
        return state != null ? state : false;
    }
    
    /**
     * 切换功能状态
     */
    public static void toggleFunctionState(String functionName) {
        boolean currentState = getFunctionState(functionName);
        setFunctionState(functionName, !currentState);
    }
    
    /**
     * 注册状态监听器
     */
    public static void registerListener(FunctionStateListener listener) {
        listeners.add(listener);
    }
    
    /**
     * 取消注册状态监听器
     */
    public static void unregisterListener(FunctionStateListener listener) {
        listeners.remove(listener);
    }
    
    /**
     * 注册Keybind状态监听器
     */
    public static void registerKeybindListener(KeybindStateListener listener) {
        keybindListeners.add(listener);
    }
    
    /**
     * 取消注册Keybind状态监听器
     */
    public static void unregisterKeybindListener(KeybindStateListener listener) {
        keybindListeners.remove(listener);
    }
    
    /**
     * 通知状态变化
     */
    private static void notifyStateChanged(String functionName, boolean enabled) {
        for (FunctionStateListener listener : listeners) {
            try {
                listener.onFunctionStateChanged(functionName, enabled);
            } catch (Exception e) {
                Log.e(TAG, "通知监听器失败: " + e.getMessage());
            }
        }
    }
    
    /**
     * 通知Keybind状态变化（支持特定功能）
     */
    private static void notifyKeybindStateChanged(String functionName, boolean enabled) {
        for (KeybindStateListener listener : keybindListeners) {
            try {
                listener.onKeybindStateChanged(functionName, enabled);
            } catch (Exception e) {
                Log.e(TAG, "通知Keybind监听器失败: " + e.getMessage());
            }
        }
    }
    
    /**
     * 通知Keybind状态变化（向后兼容）
     */
    private static void notifyKeybindStateChanged(boolean enabled) {
        // 保持向后兼容，但主要使用带功能名称的方法
        for (KeybindStateListener listener : keybindListeners) {
            try {
                listener.onKeybindStateChanged(FUNCTION_DVD_WATERMARK, enabled);
            } catch (Exception e) {
                Log.e(TAG, "通知Keybind监听器失败: " + e.getMessage());
            }
        }
    }
    
    /**
     * 获取所有功能状态
     */
    public static HashMap<String, Boolean> getAllFunctionStates() {
        return new HashMap<>(functionStates);
    }
    
    /**
     * 同步Keybind状态到功能状态
     */
    public static void syncKeybindToFunction(boolean keybindEnabled) {
        setFunctionState(FUNCTION_DVD_WATERMARK, keybindEnabled);
    }
    
    /**
     * 同步功能状态到Keybind
     */
    public static void syncFunctionToKeybind(boolean functionEnabled) {
        notifyKeybindStateChanged(functionEnabled);
    }
    
    public interface FunctionStateListener {
        void onFunctionStateChanged(String functionName, boolean enabled);
    }
    
    public interface KeybindStateListener {
        /**
         * Keybind状态变化回调（新版本）
         * @param functionName 功能名称
         * @param enabled 是否启用
         */
        void onKeybindStateChanged(String functionName, boolean enabled);
        
        /**
         * Keybind状态变化回调（旧版本，向后兼容）
         * @param enabled 是否启用
         */
        void onKeybindStateChanged(boolean enabled);
    }
}