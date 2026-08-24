// HitBoxNative.java
package com.example.xposedfloatingwindow;

public class HitBoxNative {
    static {
        System.loadLibrary("libajarAI");
    }
    
    // 设置检测距离
    public static native void setDetectionDistance(float distance);
    
    // 设置碰撞箱目标值
    public static native void setHitboxTargets(float oldChainTarget, float newChainTarget);
    
    // 单独设置旧链目标值
    public static native void setOldChainTarget(float targetValue);
    
    // 单独设置新链目标值  
    public static native void setNewChainTarget(float targetValue);
    
    // 开始自动修改
    public static native void startAutoModify();
    
    // 停止自动修改
    public static native void stopAutoModify();
    
    // 单次修改
    public static native void autoModifyHitboxByPosition();
}