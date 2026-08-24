package com.example.xposedfloatingwindow;

import android.view.Choreographer;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public class FpsShowing {
    private static FpsShowing instance;
    private FpsUpdateListener fpsUpdateListener;
    private volatile boolean isMonitoring = false;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    
    // FPS计算变量
    private final AtomicInteger frameCount = new AtomicInteger(0);
    private final AtomicLong lastUpdateTime = new AtomicLong(0);
    private static final long UPDATE_INTERVAL = 5000L;
    
    // Choreographer相关
    private Choreographer choreographer;
    private Choreographer.FrameCallback frameCallback;
    
    // FPS历史记录（用于平滑显示）
    private final int[] fpsHistory = new int[5];
    private int historyIndex = 0;
    
    public interface FpsUpdateListener {
        void onFpsUpdated(int fps);
    }

    private FpsShowing() {
        for (int i = 0; i < fpsHistory.length; i++) {
            fpsHistory[i] = 0;
        }
    }

    public static FpsShowing getInstance() {
        if (instance == null) {
            synchronized (FpsShowing.class) {
                if (instance == null) {
                    instance = new FpsShowing();
                }
            }
        }
        return instance;
    }

    /**
     * 开始FPS监控（使用Choreographer）
     */
    public void startMonitoring(FpsUpdateListener listener) {
        android.util.Log.d("fpstest", "开始Choreographer FPS监控");
        
        if (isMonitoring) {
            android.util.Log.d("fpstest", "FPS监控已经在运行中");
            return;
        }
        
        this.fpsUpdateListener = listener;
        this.isMonitoring = true;
        this.frameCount.set(0);
        this.lastUpdateTime.set(System.currentTimeMillis());
        
        // 在主线程初始化Choreographer
        uiHandler.post(new Runnable() {
            @Override
            public void run() {
                try {
                    choreographer = Choreographer.getInstance();
                    frameCallback = new Choreographer.FrameCallback() {
                        @Override
                        public void doFrame(long frameTimeNanos) {
                            if (!isMonitoring) {
                                return;
                            }
                            
                            // 增加帧计数
                            frameCount.incrementAndGet();
                            
                            // 继续监听下一帧
                            if (isMonitoring && choreographer != null) {
                                choreographer.postFrameCallback(this);
                            }
                        }
                    };
                    
                    // 开始监听帧
                    choreographer.postFrameCallback(frameCallback);
                    android.util.Log.d("fpstest", "Choreographer帧回调已注册");
                } catch (Exception e) {
                    android.util.Log.d("fpstest", "启动Choreographer失败: " + e.getMessage());
                    // 备用方案：使用Handler定时模拟
                }
            }
        });
        
        // 启动定时更新任务
        startUpdateTask();
    }

   

    private void startUpdateTask() {
        uiHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!isMonitoring || fpsUpdateListener == null) {
                    return;
                }
                
                calculateAndUpdateFps();
                
                // 继续下一次更新
                if (isMonitoring) {
                    uiHandler.postDelayed(this, UPDATE_INTERVAL);
                }
            }
        }, UPDATE_INTERVAL);
    }

    private void calculateAndUpdateFps() {
        long currentTime = System.currentTimeMillis();
        long lastTime = lastUpdateTime.getAndSet(currentTime);
        long elapsed = currentTime - lastTime;
        
        if (elapsed <= 0) {
            elapsed = 1;
        }
        
        int count = frameCount.getAndSet(0);
        int fps = (int) (count * 1000.0 / elapsed);
        
        // 限制FPS范围
        fps = Math.max(0, Math.min(fps, 120));
        
        // 平滑处理
        fps = getSmoothedFps(fps);
        
        android.util.Log.d("fpstest", "计算出的FPS: " + fps + " (帧数: " + count + ", 时间: " + elapsed + "ms)");
        
        // 回调更新
        if (fpsUpdateListener != null) {
            try {
                fpsUpdateListener.onFpsUpdated(fps);
            } catch (Exception e) {
                android.util.Log.d("fpstest", "FPS回调异常: " + e.getMessage());
            }
        }
    }

    /**
     * 获取平滑后的FPS值
     */
    private int getSmoothedFps(int currentFps) {
        fpsHistory[historyIndex] = currentFps;
        historyIndex = (historyIndex + 1) % fpsHistory.length;
        
        int sum = 0;
        int validCount = 0;
        for (int fps : fpsHistory) {
            if (fps > 0) {
                sum += fps;
                validCount++;
            }
        }
        
        return validCount > 0 ? sum / validCount : currentFps;
    }

    public void stopMonitoring() {
        if (!isMonitoring) {
            return;
        }
        
        android.util.Log.d("fpstest", "停止FPS监控");
        isMonitoring = false;
        fpsUpdateListener = null;
        frameCount.set(0);
        
        // 移除Choreographer回调
        uiHandler.post(new Runnable() {
            @Override
            public void run() {
                if (choreographer != null && frameCallback != null) {
                    choreographer.removeFrameCallback(frameCallback);
                }
            }
        });
        
        uiHandler.removeCallbacksAndMessages(null);
        
        // 重置历史记录
        for (int i = 0; i < fpsHistory.length; i++) {
            fpsHistory[i] = 0;
        }
        historyIndex = 0;
    }
public void recordFrame() {
    if (!isMonitoring) {
        return;
    }
    frameCount.incrementAndGet();
}
    public boolean isMonitoring() {
        return isMonitoring;
    }
    
    /**
     * 强制更新FPS显示
     */
    public void forceUpdateFps(int fps) {
        if (fpsUpdateListener != null) {
            fpsUpdateListener.onFpsUpdated(fps);
        }
    }
}