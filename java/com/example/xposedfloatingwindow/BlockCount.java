package com.example.xposedfloatingwindow;

import android.util.Log;
import android.os.Handler;
import android.os.Looper;

public class BlockCount {
    private static final String TAG = "BlockCountMonitor";
    
    // 加载原生库
    static {
        try {
            System.loadLibrary("libajarAI");
            Log.d(TAG, "原生库加载成功: libajarAI");
        } catch (UnsatisfiedLinkError e) {
            Log.e(TAG, "加载原生库失败: " + e.getMessage());
        }
    }
    
    // 声明原生方法
    public static native boolean IsBlock();          // 检测是否是方块
    public static native int BlockNum();             // 获取方块数量
    public static native boolean initChains();       // 初始化指针链
    public static native void startMonitoring();     // 开始持续监控
    public static native void stopMonitoring();      // 停止持续监控
    public static native boolean isMonitoring();     // 检查监控状态
    public static native int getDetectionCount();    // 获取检测次数统计
    
    // 方块检测相关变量
    private static Boolean lastBooleanValue = null;
    private static int lastBlockCount = 0;
    private static int javaDetectionCount = 0;
    
    // 方块数量变化速率计算相关变量
    private static long rateCalculationStartTime = 0; // 速率计算开始时间
    private static int rateCalculationStartCount = 0; // 速率计算开始时的方块数量
    private static int totalReduction = 0; // 总减少量
    private static double currentBlockRate = 0.0; // 当前方块减少速率
    private static boolean isRateCalculating = false; // 是否正在计算速率
    private static Handler rateCalculationHandler; // 速率计算Handler
    private static Runnable rateCalculationRunnable; // 速率计算Runnable
    private static final long RATE_CALCULATION_INTERVAL = 100; // 100ms更新一次速率
    private static final double MIN_RATE_THRESHOLD = 0.2; // 最小变化速率阈值（0.2 blocks/s = 5秒1个方块）
    private static final long MAX_NO_CHANGE_TIME = 5000; // 5秒无变化则停止计算
    
    // 持续检测相关变量
    private static Handler blockDetectionHandler;
    private static Runnable blockDetectionRunnable;
    private static boolean isBlockDetectionRunning = false;
    private static final long BLOCK_DETECTION_INTERVAL = 500; // 500ms检测间隔
    
    // 平滑动画相关变量
    private static int targetBlockCount = 0;
    private static int displayedBlockCount = 0;
    private static Handler smoothAnimationHandler;
    private static Runnable smoothAnimationRunnable;
    private static final long SMOOTH_ANIMATION_INTERVAL = 50; // 50ms动画间隔
    private static final int SMOOTH_ANIMATION_STEP = 1; // 每次变化1个
    
    // 添加：是否已初始化标志
    private static boolean isInitialized = false;
    // 添加：防重复启动标志
    private static boolean isStarting = false;
    
    // 单次检测方法
    public static DetectionResult detectOnce() {
        javaDetectionCount++;
        
        // 检测布尔值
        boolean currentBoolean = IsBlock();
        Log.d(TAG, String.format("[%d] IsBlock 检测: %s", 
              javaDetectionCount, currentBoolean ? "是方块 ✓" : "不是方块 ✗"));
        
        DetectionResult result = new DetectionResult();
        result.isBlock = currentBoolean;
        result.detectionCount = javaDetectionCount;
        result.timestamp = System.currentTimeMillis();
        
        // 检查布尔值变化
        if (lastBooleanValue != null && lastBooleanValue != currentBoolean) {
            Log.d(TAG, String.format("⚠️ IsBlock 值变化: %s -> %s", 
                  lastBooleanValue ? "是方块" : "不是方块",
                  currentBoolean ? "是方块" : "不是方块"));
            result.booleanChanged = true;
        }
        lastBooleanValue = currentBoolean;
        
        // 如果检测到方块，获取方块数量
        if (currentBoolean) {
            int blockCount = BlockNum();
            
            result.blockCount = blockCount;
            
            Log.d(TAG, String.format("📦 检测到方块! 数量: %d", blockCount));
            
            // 检查数量变化
            if (lastBlockCount != 0 && lastBlockCount != blockCount) {
                Log.d(TAG, String.format("🔄 方块数量变化: %d -> %d", 
                      lastBlockCount, blockCount));
                result.blockCountChanged = true;
                
                // 检查是否是减少（需要计算速率）
                if (blockCount < lastBlockCount) {
                    Log.d(TAG, String.format("检测到方块减少: %d -> %d, 开始计算速率", 
                          lastBlockCount, blockCount));
                    startRateCalculation(lastBlockCount, blockCount);
                } else {
                    // 如果是增加，停止速率计算并重置
                    stopRateCalculation();
                    currentBlockRate = 0.0;
                }
            }
            lastBlockCount = blockCount;
        } else {
            Log.d(TAG, "🌫️ 当前位置无方块");
            result.blockCount = 0;
            lastBlockCount = 0;
            // 无方块时停止速率计算
            stopRateCalculation();
            currentBlockRate = 0.0;
        }
        
        // 每10次检测输出一次统计
        if (javaDetectionCount % 10 == 0) {
            Log.i(TAG, String.format("检测统计: 已检测 %d 次", javaDetectionCount));
        }
        
        return result;
    }
    
    // 开始计算方块减少速率
    private static void startRateCalculation(int oldCount, int newCount) {
        // 如果还没有开始计算，初始化
        if (!isRateCalculating) {
            rateCalculationStartTime = System.currentTimeMillis();
            rateCalculationStartCount = oldCount;
            totalReduction = oldCount - newCount;
            isRateCalculating = true;
            currentBlockRate = 0.0;
            
            Log.d(TAG, String.format("开始速率计算: 从 %d 减少到 %d, 初始减少量=%d", 
                  oldCount, newCount, totalReduction));
        } else {
            // 如果已经在计算，更新总减少量
            int newReduction = rateCalculationStartCount - newCount;
            if (newReduction > totalReduction) {
                totalReduction = newReduction;
                Log.d(TAG, String.format("更新减少量: 总减少量=%d", totalReduction));
            }
        }
        
        // 启动或重启速率计算循环
        startRateCalculationLoop();
    }
    
    // 启动速率计算循环
    private static void startRateCalculationLoop() {
        // 先停止之前的循环
        if (rateCalculationHandler != null && rateCalculationRunnable != null) {
            rateCalculationHandler.removeCallbacks(rateCalculationRunnable);
        }
        
        // 创建新的循环
        rateCalculationHandler = new Handler(Looper.getMainLooper());
        rateCalculationRunnable = new Runnable() {
            @Override
            public void run() {
                if (!isRateCalculating) {
                    return;
                }
                
                long currentTime = System.currentTimeMillis();
                long timePassed = currentTime - rateCalculationStartTime;
                
                // 获取当前方块数量
                int currentCount = getCurrentBlockCount();
                
                // 检查是否还有方块
                if (currentCount <= 0) {
                    Log.d(TAG, "方块数量为0，停止速率计算");
                    currentBlockRate = 0.0;
                    stopRateCalculation();
                    updateDisplay();
                    return;
                }
                
                // 计算当前总减少量
                int currentTotalReduction = rateCalculationStartCount - currentCount;
                if (currentTotalReduction > totalReduction) {
                    totalReduction = currentTotalReduction;
                }
                
                // 如果总减少量为0，不需要计算速率
                if (totalReduction <= 0) {
                    currentBlockRate = 0.0;
                    updateDisplay();
                } else {
                    // 计算平均减少速率：速率 = 总减少量 / 经过的时间(秒)
                    double timeInSeconds = timePassed / 1000.0;
                    if (timeInSeconds > 0) {
                        // 计算平均减少速率（blocks/s）
                        double averageRate = totalReduction / timeInSeconds;
                        
                        // 保留两位小数
                        averageRate = Math.round(averageRate * 100.0) / 100.0;
                        
                        Log.d(TAG, String.format("速率计算: 总减少=%d, 用时=%.1fs, 平均速率=%.2f blocks/s", 
                              totalReduction, timeInSeconds, averageRate));
                        
                        // 检查是否超过最大无变化时间
                        if (timePassed > MAX_NO_CHANGE_TIME) {
                            Log.d(TAG, String.format("超过 %dms 无新变化，停止计算", MAX_NO_CHANGE_TIME));
                            currentBlockRate = 0.0;
                            stopRateCalculation();
                        } else if (averageRate < MIN_RATE_THRESHOLD) {
                            // 如果速率小于阈值，停止计算并归零
                            currentBlockRate = 0.0;
                            stopRateCalculation();
                            Log.d(TAG, String.format("速率 %.2f < 阈值 %.1f，停止计算", 
                                  averageRate, MIN_RATE_THRESHOLD));
                        } else {
                            currentBlockRate = averageRate;
                        }
                        
                        // 更新显示
                        updateDisplay();
                    }
                }
                
                // 继续下一次计算
                if (isRateCalculating) {
                    rateCalculationHandler.postDelayed(this, RATE_CALCULATION_INTERVAL);
                }
            }
        };
        
        // 立即开始计算
        rateCalculationHandler.post(rateCalculationRunnable);
    }
    
    // 停止速率计算
    private static void stopRateCalculation() {
        isRateCalculating = false;
        if (rateCalculationHandler != null && rateCalculationRunnable != null) {
            rateCalculationHandler.removeCallbacks(rateCalculationRunnable);
            rateCalculationRunnable = null;
        }
    }
    
    // 获取当前方块数量（优先使用显示值，如果没有显示值则使用最后检测值）
    private static int getCurrentBlockCount() {
        // 优先使用显示值（如果有动画效果）
        if (displayedBlockCount > 0) {
            return displayedBlockCount;
        }
        
        // 如果显示值为0，返回最后检测到的方块数量
        if (lastBlockCount > 0) {
            return lastBlockCount;
        }
        
        return 0;
    }
    
    // 获取当前方块减少速率
    public static double getBlockReductionRate() {
        return currentBlockRate;
    }
    
    // 平滑更新数字动画
    private static void startSmoothAnimation(int newCount) {
        targetBlockCount = newCount;
        
        // 如果动画已经在运行，停止它
        if (smoothAnimationHandler != null && smoothAnimationRunnable != null) {
            smoothAnimationHandler.removeCallbacks(smoothAnimationRunnable);
            smoothAnimationRunnable = null;
        }
        
        // 如果显示值已经是目标值，直接更新
        if (displayedBlockCount == targetBlockCount) {
            updateDisplay();
            return;
        }
        
        smoothAnimationHandler = new Handler(Looper.getMainLooper());
        smoothAnimationRunnable = new Runnable() {
            @Override
            public void run() {
                if (displayedBlockCount < targetBlockCount) {
                    // 增加
                    displayedBlockCount += SMOOTH_ANIMATION_STEP;
                    if (displayedBlockCount > targetBlockCount) {
                        displayedBlockCount = targetBlockCount;
                    }
                } else if (displayedBlockCount > targetBlockCount) {
                    // 减少
                    displayedBlockCount -= SMOOTH_ANIMATION_STEP;
                    if (displayedBlockCount < targetBlockCount) {
                        displayedBlockCount = targetBlockCount;
                    }
                }
                
                // 更新显示
                updateDisplay();
                
                // 如果还没达到目标值，继续动画
                if (displayedBlockCount != targetBlockCount) {
                    smoothAnimationHandler.postDelayed(this, SMOOTH_ANIMATION_INTERVAL);
                } else {
                    // 动画完成后
                    Log.d(TAG, String.format("平滑动画完成: 显示值=%d, 目标值=%d", 
                          displayedBlockCount, targetBlockCount));
                }
            }
        };
        
        smoothAnimationHandler.post(smoothAnimationRunnable);
    }
    
    // 更新显示到DynamicIsland
    private static void updateDisplay() {
        boolean isBlock = displayedBlockCount > 0;
        DynamicIsland.updateBlockDetectionDisplay(isBlock, displayedBlockCount, currentBlockRate);
    }
    
    // 开始持续检测方块并显示在DynamicIsland中
    public static void Startall() {
        if (isBlockDetectionRunning) {
            Log.i(TAG, "方块检测已经在运行");
            return;
        }
        
        // 防止重复启动
        if (isStarting) {
            Log.i(TAG, "方块检测正在启动中，请稍候");
            return;
        }
        
        isStarting = true;
        
        try {
            Log.i(TAG, "开始持续方块检测...");
            
            // 初始化指针链（只在第一次时初始化）
            if (!isInitialized) {
                if (!initChains()) {
                    Log.e(TAG, "指针链初始化失败，无法开始方块检测");
                    isStarting = false;
                    return;
                }
                isInitialized = true;
                Log.d(TAG, "指针链初始化成功");
            }
            
            isBlockDetectionRunning = true;
            displayedBlockCount = 0;
            targetBlockCount = 0;
            currentBlockRate = 0.0;
            isRateCalculating = false;
            
            // 在DynamicIsland中显示方块检测框
            DynamicIsland.showBlockDetectionBox(true);
            
            // 清理旧的Handler和Runnable
            if (blockDetectionHandler != null && blockDetectionRunnable != null) {
                blockDetectionHandler.removeCallbacks(blockDetectionRunnable);
                blockDetectionRunnable = null;
            }
            
            // 创建新的Handler用于循环检测
            blockDetectionHandler = new Handler(Looper.getMainLooper());
            
            blockDetectionRunnable = new Runnable() {
                @Override
                public void run() {
                    if (!isBlockDetectionRunning) {
                        return;
                    }
                    
                    try {
                        // 检测是否方块
                        boolean isBlock = IsBlock();
                        
                        if (isBlock) {
                            // 获取方块数量
                            int blockCount = BlockNum();
                            
                            // 记录本次检测时的方块数量
                            int previousBlockCount = lastBlockCount;
                            
                            // 检查方块数量是否减少（需要计算速率）
                            if (previousBlockCount > 0 && blockCount < previousBlockCount) {
                                Log.d(TAG, String.format("检测到方块减少: %d -> %d, 开始/更新速率计算", 
                                      previousBlockCount, blockCount));
                                startRateCalculation(previousBlockCount, blockCount);
                            } else if (blockCount > previousBlockCount) {
                                // 如果方块数量增加，停止速率计算
                                stopRateCalculation();
                                currentBlockRate = 0.0;
                                Log.d(TAG, "方块数量增加，停止速率计算");
                            }
                            // 如果方块数量不变，保持当前速率计算状态
                            
                            // 更新最后检测的方块数量
                            lastBlockCount = blockCount;
                            
                            // 使用平滑动画更新显示
                            startSmoothAnimation(blockCount);
                            
                            Log.d(TAG, String.format("检测到方块: 数量=%d (显示: %d, 速率: %.2f blocks/s)", 
                                  blockCount, displayedBlockCount, currentBlockRate));
                        } else {
                            // 没有方块，停止速率计算
                            stopRateCalculation();
                            currentBlockRate = 0.0;
                            lastBlockCount = 0;
                            
                            // 平滑减少到0
                            startSmoothAnimation(0);
                            
                            Log.d(TAG, "当前位置无方块 (显示: " + displayedBlockCount + ")");
                        }
                        
                        // 检查状态变化
                        if (lastBooleanValue != null && lastBooleanValue != isBlock) {
                            Log.d(TAG, String.format("方块状态变化: %s -> %s", 
                                  lastBooleanValue ? "有方块" : "无方块",
                                  isBlock ? "有方块" : "无方块"));
                        }
                        lastBooleanValue = isBlock;
                        
                    } catch (Exception e) {
                        Log.e(TAG, "方块检测异常: " + e.getMessage(), e);
                    }
                    
                    // 继续下一次检测
                    if (isBlockDetectionRunning && blockDetectionHandler != null && blockDetectionRunnable != null) {
                        blockDetectionHandler.postDelayed(this, BLOCK_DETECTION_INTERVAL);
                    }
                }
            };
            
            // 开始第一次检测
            blockDetectionHandler.post(blockDetectionRunnable);
            
            Log.i(TAG, "方块检测启动成功");
            
        } catch (Exception e) {
            Log.e(TAG, "启动方块检测时发生异常: " + e.getMessage(), e);
            isBlockDetectionRunning = false;
        } finally {
            isStarting = false;
        }
    }
    
    // 停止方块检测
    public static void Stopall() {
        if (!isBlockDetectionRunning) {
            Log.i(TAG, "方块检测没有在运行");
            return;
        }
        
        Log.i(TAG, "停止方块检测...");
        
        isBlockDetectionRunning = false;
        
        // 移除检测任务
        if (blockDetectionHandler != null && blockDetectionRunnable != null) {
            blockDetectionHandler.removeCallbacks(blockDetectionRunnable);
            blockDetectionRunnable = null;
        }
        
        // 停止平滑动画
        if (smoothAnimationHandler != null && smoothAnimationRunnable != null) {
            smoothAnimationHandler.removeCallbacks(smoothAnimationRunnable);
            smoothAnimationRunnable = null;
        }
        
        // 停止速率计算
        stopRateCalculation();
        
        // 在DynamicIsland中隐藏方块检测框
        DynamicIsland.showBlockDetectionBox(false);
        
        // 重置状态
        displayedBlockCount = 0;
        targetBlockCount = 0;
        currentBlockRate = 0.0;
        lastBooleanValue = null;
        lastBlockCount = 0;
        rateCalculationStartTime = 0;
        rateCalculationStartCount = 0;
        totalReduction = 0;
        isRateCalculating = false;
        
        Log.i(TAG, "方块检测已停止");
    }
    
    // 检查方块检测是否在运行
    public static boolean isBlockDetectionRunning() {
        return isBlockDetectionRunning;
    }
    
    // 获取当前显示的方法数量
    public static int getDisplayedBlockCount() {
        return displayedBlockCount;
    }
    
    // 获取当前是否有方块
    public static boolean isBlockPresent() {
        return displayedBlockCount > 0;
    }
    
    // 获取当前方块减少速率
    public static double getCurrentBlockRate() {
        return currentBlockRate;
    }
    
    // 获取方块检测统计
    public static String getBlockDetectionStats() {
        return String.format("方块检测: %s, 方块数量: %d, 速率: %.2f blocks/s, 检测次数: %d",
                isBlockPresent() ? "有方块" : "无方块",
                displayedBlockCount,
                currentBlockRate,
                javaDetectionCount);
    }
    
    // 重置检测状态
    public static void reset() {
        lastBooleanValue = null;
        lastBlockCount = 0;
        javaDetectionCount = 0;
        displayedBlockCount = 0;
        targetBlockCount = 0;
        currentBlockRate = 0.0;
        rateCalculationStartTime = 0;
        rateCalculationStartCount = 0;
        totalReduction = 0;
        stopRateCalculation();
        isRateCalculating = false;
        Log.d(TAG, "检测状态已重置");
    }
    
    // 完全清理资源
    public static void cleanup() {
        Stopall();
        isInitialized = false;
        
        // 清理所有Handler
        if (blockDetectionHandler != null) {
            blockDetectionHandler.removeCallbacksAndMessages(null);
        }
        if (rateCalculationHandler != null) {
            rateCalculationHandler.removeCallbacksAndMessages(null);
        }
        if (smoothAnimationHandler != null) {
            smoothAnimationHandler.removeCallbacksAndMessages(null);
        }
        
        Log.d(TAG, "所有资源已清理");
    }
    
    // 检测结果类
    public static class DetectionResult {
        public boolean isBlock;
        public int blockCount;
        public int detectionCount;
        public long timestamp;
        public boolean booleanChanged;
        public boolean blockCountChanged;
        public double blockReductionRate;
        
        @Override
        public String toString() {
            return String.format("检测#%d: %s, 数量: %d, 速率: %.2f blocks/s, 时间: %tT",
                    detectionCount,
                    isBlock ? "方块" : "空气",
                    blockCount,
                    blockReductionRate,
                    timestamp);
        }
    }
}