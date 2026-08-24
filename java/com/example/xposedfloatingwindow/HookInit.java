package com.example.xposedfloatingwindow;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.util.Log;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.widget.Toast;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import com.example.xposedfloatingwindow.Menu.*;
import java.net.SocketAddress;

public class HookInit implements IXposedHookLoadPackage {
    
    private static final String TARGET_PACKAGE = "com.mojang.minecraftpe";
    private static final String MAIN_ACTIVITY = "com.mojang.minecraftpe.MainActivity";
    private static final String MODULE_PACKAGE = "com.example.xposedfloatingwindow";
    
    private boolean isFloatingWindowAdded = false;
    private FloWindow floWindow;
    private DynamicIsland dynamicIsland;
    private ClassLoader targetClassLoader;
    private FpsShowing fpsCalculator;
    
    private static long lastNetworkLatency = 0;
    private static long lastRealNetworkTime = 0;
    private static final Handler networkHandler = new Handler(Looper.getMainLooper());
    private static boolean isLatencyMonitoring = false;
    private static final long LATENCY_UPDATE_INTERVAL = 5000;
    
    private Bitmap arrowBitmap;
    private Bitmap iconBitmap;
    private Bitmap imageBitmap;
    
    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        
        
        targetClassLoader = lpparam.classLoader;
        dynamicIsland = new DynamicIsland();
        
        hookActivityThread();
        startDelayedDetection();
        
        hookViewMethods(targetClassLoader);
        hookSocketMethods(targetClassLoader);
    }
    
    private void hookSocketMethods(ClassLoader classLoader) {
        try {
            XposedHelpers.findAndHookMethod("java.net.Socket", 
                classLoader, "connect", 
                SocketAddress.class, int.class, new XC_MethodHook() {
                
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    param.setObjectExtra("socket_start_time", System.currentTimeMillis());
                }
                
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    Long startTime = (Long) param.getObjectExtra("socket_start_time");
                    if (startTime != null) {
                        long latency = System.currentTimeMillis() - startTime;
                        
                        if (latency > 10) {
                            handleRealNetworkLatency(latency);
                        } else {
                            handleRealNetworkLatency(0);
                        }
                    }
                }
            });
        } catch (Throwable e) {
            Log.e("HookInit", "hookSocketMethods connect 1 失败: " + e.getMessage());
        }

        try {
            XposedHelpers.findAndHookMethod("java.net.Socket", 
                classLoader, "connect", 
                SocketAddress.class, int.class, new XC_MethodHook() {
                
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    if (param.hasThrowable()) {
                        handleRealNetworkLatency(999);
                    }
                }
            });
        } catch (Throwable e) {
            Log.e("HookInit", "hookSocketMethods connect 2 失败: " + e.getMessage());
        }
    }

    private static void handleRealNetworkLatency(long latency) {
        lastNetworkLatency = latency;
        lastRealNetworkTime = System.currentTimeMillis();
        
        startPeriodicLatencyUpdate();
    }

    private static void startPeriodicLatencyUpdate() {
        if (isLatencyMonitoring) {
            return;
        }
        
        isLatencyMonitoring = true;
        
        networkHandler.post(new Runnable() {
            @Override
            public void run() {
                updateDisplayWithCurrentLatency();
            }
        });
        
        networkHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!isLatencyMonitoring) {
                    return;
                }
                
                updateDisplayWithCurrentLatency();
                networkHandler.postDelayed(this, LATENCY_UPDATE_INTERVAL);
            }
        }, LATENCY_UPDATE_INTERVAL);
    }

    private static void updateDisplayWithCurrentLatency() {
        long timeSinceLastRequest = System.currentTimeMillis() - lastRealNetworkTime;
        
        long currentLatencyToShow;
        if (timeSinceLastRequest > 60000) {
            currentLatencyToShow = 0;
        } else {
            currentLatencyToShow = lastNetworkLatency;
        }
        
        updateDynamicIslandLatency(currentLatencyToShow);
    }

    private static void stopPeriodicLatencyUpdate() {
        isLatencyMonitoring = false;
        networkHandler.removeCallbacksAndMessages(null);
    }

    private static void updateDynamicIslandLatency(final long latency) {
        networkHandler.post(new Runnable() {
            @Override
            public void run() {
                if (DynamicIsland.isInitialized()) {
                    DynamicIsland.updateNetworkLatency(latency);
                }
            }
        });
    }

    public static long getCurrentNetworkLatency() {
        return lastNetworkLatency;
    }
    
    private void hookViewMethods(ClassLoader classLoader) {
        try {
            XposedHelpers.findAndHookMethod(
                "android.view.View",
                classLoader,
                "draw",
                "android.graphics.Canvas",
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        if (fpsCalculator != null) {
                            fpsCalculator.recordFrame();
                        }
                    }
                }
            );
        } catch (Throwable e) {
            Log.e("HookInit", "hookViewMethods 失败: " + e.getMessage());
        }
    }

    private void startDelayedDetection() {
        new Thread(() -> {
            for (int i = 0; i < 20 && !isFloatingWindowAdded; i++) {
                try {
                    Thread.sleep(10);
                    tryDirectHook();
                } catch (InterruptedException e) {
                    break;
                }
            }
        }).start();
    }

    private void tryDirectHook() {
        try {
            Class<?> mainActivityClass = XposedHelpers.findClassIfExists(MAIN_ACTIVITY, targetClassLoader);
            if (mainActivityClass != null) {
                // 改为 hook onCreate 方法
                hookOnCreate(mainActivityClass);
            }
        } catch (Exception e) {
            Log.d("HookInit", "tryDirectHook 失败: " + e.getMessage());
        }
    }

    private void hookActivityThread() {
        try {
            Class<?> activityThreadClass = XposedHelpers.findClass("android.app.ActivityThread", targetClassLoader);
            Object activityThread = XposedHelpers.callStaticMethod(activityThreadClass, "currentActivityThread");
            
            Handler mH = (Handler) XposedHelpers.getObjectField(activityThread, "mH");
            
            XposedHelpers.findAndHookMethod(Handler.class, "dispatchMessage", Message.class, 
                new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    Message msg = (Message) param.args[0];
                    if (msg.what == 100 || msg.what == 159) {
                        try {
                            Object record = msg.obj;
                            Intent intent = (Intent) XposedHelpers.getObjectField(record, "intent");
                            ComponentName component = intent.getComponent();
                            
                            if (component != null && 
                                component.getPackageName().equals(TARGET_PACKAGE) &&
                                MAIN_ACTIVITY.equals(component.getClassName())) {
                                
                                Class<?> activityClass = targetClassLoader.loadClass(MAIN_ACTIVITY);
                                // 改为 hook onCreate 方法
                                hookOnCreate(activityClass);
                            }
                        } catch (Exception e) {
                            Log.e("HookInit", "hookActivityThread 内部异常: " + e.getMessage());
                        }
                    }
                }
            });
        } catch (Exception e) {
            Log.e("HookInit", "hookActivityThread 失败: " + e.getMessage());
        }
    }

    // 将 hookOnResume 改为 hookOnCreate
    private void hookOnCreate(Class<?> activityClass) {
        try {
            XposedHelpers.findAndHookMethod(activityClass, "onCreate", 
                android.os.Bundle.class,
                new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    final Activity activity = (Activity) param.thisObject;
                    if (!isFloatingWindowAdded) {
                        Log.d("HookInit", "检测到目标Activity onCreate，5秒后添加悬浮窗");
                        
                        // 延迟5秒后执行
                        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                Log.d("HookInit", "延迟5秒后，开始添加悬浮窗");
                                addFloatingWindow(activity);
                                OpenGLDrawer.initialize(activity);
                            }
                        }, 1); // 5000毫秒 = 5秒
                    } else {
                        Log.d("HookInit", "悬浮窗已添加，跳过重复添加");
                    }
                }
            });
        } catch (Exception e) {
            Log.e("HookInit", "hookOnCreate 失败: " + e.getMessage());
        }
    }

    private void addFloatingWindow(final Activity activity) {
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                if (activity.isFinishing() || isFloatingWindowAdded) {
                    Log.d("HookInit", "Activity 已结束或悬浮窗已添加，跳过");
                    return;
                }
                
                decryptAndLoadImages(activity);
                
                if (floWindow == null) {
                    floWindow = new FloWindow(activity);
                    Log.d("HookInit", "创建新的悬浮窗实例");
                }
                
                if (iconBitmap != null) {
                    floWindow.setIconBitmap(iconBitmap);
                    Log.d("HookInit", "设置图标Bitmap");
                }
                
                floWindow.addFloatingWindow();
                Log.d("HookInit", "悬浮窗已添加到窗口");
                    
                Background.setActivity(activity);
                Log.d("HookInit", "设置背景Activity");
                    Uitest uitest = Uitest.getInstance(activity);
                MainMenu.setActivity3(activity);
                Icon.setActivity2(activity);
                StartAnimationMenu.setActivity(activity);
                Log.d("HookInit", "各菜单组件Activity已设置");
                
                if (dynamicIsland != null) {
                    dynamicIsland.init(activity);
                    Log.d("HookInit", "DynamicIsland 已初始化");
                    if (imageBitmap != null) {
                        dynamicIsland.setImageBitmap(imageBitmap);
                        Log.d("HookInit", "设置DynamicIsland图片");
                    }
                }
                
                isFloatingWindowAdded = true;
                startPeriodicLatencyUpdate();
                Log.d("HookInit", "悬浮窗状态已标记为已添加，开始网络延迟监控");
                
                showToast(activity, "悬浮窗加载成功");
                Log.d("HookInit", "悬浮窗加载完成，显示Toast");
                
            } catch (Exception e) {
                Log.e("HookInit", "添加悬浮窗异常: " + e.getMessage());
                e.printStackTrace();
            }
        });
    }

    private void decryptAndLoadImages(Context context) {
        try {
            Context moduleContext = context.createPackageContext(MODULE_PACKAGE, 
                Context.CONTEXT_IGNORE_SECURITY);
        
            arrowBitmap = PngUnlock.getArrowPng(moduleContext);
            iconBitmap = PngUnlock.getIconPng(moduleContext);
            imageBitmap = PngUnlock.getImagePng(moduleContext);
            
            Log.d("HookInit", "图片解密加载完成 - 箭头: " + (arrowBitmap != null) + 
                  ", 图标: " + (iconBitmap != null) + 
                  ", 图片: " + (imageBitmap != null));
            
        } catch (Exception e) {
            Log.e("HookInit", "解密和加载图片异常: " + e.getMessage());
        }
    }

    private void showToast(final Activity activity, final String message) {
        activity.runOnUiThread(() -> {
            Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
        });
    }
    
    // 清理资源
    public void cleanup() {
        // 停止网络延迟监控
        stopPeriodicLatencyUpdate();
        
        Log.d("HookInit", "资源清理完成");
    }
}