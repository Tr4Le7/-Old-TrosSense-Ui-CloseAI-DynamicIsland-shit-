// StateSyncManager.java
package com.example.xposedfloatingwindow;

import android.util.Log;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;

/**
 * 状态同步管理器 - 负责管理悬浮按钮和功能栏之间的状态同步
 */
public class StateSyncManager {
    private static final String TAG = "StateSyncManager";
    
    private static StateSyncManager instance;
    private final HashMap<String, Boolean> functionStates = new HashMap<>();
    private final Set<StateChangeListener> listeners = new HashSet<>();
    
    // 功能名称常量
    public static final String FUNCTION_HITBOX = "HitBox";
    // 可以添加其他功能常量...
    
    private StateSyncManager() {
        // 私有构造函数
    }
    
    public static StateSyncManager getInstance() {
        if (instance == null) {
            synchronized (StateSyncManager.class) {
                if (instance == null) {
                    instance = new StateSyncManager();
                }
            }
        }
        return instance;
    }
    
    /**
     * 设置功能状态并触发相应逻辑
     */
    public void setFunctionState(String functionName, boolean enabled, boolean triggerLogic) {
        Boolean currentState = functionStates.get(functionName);
        if (currentState != null && currentState == enabled) {
            return; // 状态未变化
        }
        
        functionStates.put(functionName, enabled);
        Log.d(TAG, "设置功能状态: " + functionName + " = " + enabled + ", 触发逻辑: " + triggerLogic);
        
        // 通知所有监听器
        for (StateChangeListener listener : listeners) {
            listener.onStateChanged(functionName, enabled, triggerLogic);
        }
    }
    
    /**
     * 获取功能状态
     */
    public boolean getFunctionState(String functionName) {
        Boolean state = functionStates.get(functionName);
        return state != null ? state : false;
    }
    
    /**
     * 初始化功能状态
     */
    public void initFunctionState(String functionName, boolean initialState) {
        if (!functionStates.containsKey(functionName)) {
            functionStates.put(functionName, initialState);
        }
    }
    
    /**
     * 注册状态监听器
     */
    public void registerListener(StateChangeListener listener) {
        listeners.add(listener);
    }
    
    /**
     * 取消注册状态监听器
     */
    public void unregisterListener(StateChangeListener listener) {
        listeners.remove(listener);
    }
    
    /**
     * 状态变化监听接口
     */
    public interface StateChangeListener {
        void onStateChanged(String functionName, boolean enabled, boolean triggerLogic);
    }
}