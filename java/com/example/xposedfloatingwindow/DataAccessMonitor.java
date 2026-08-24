package com.example.xposedfloatingwindow;

import android.util.Log;
import java.io.File;
import java.util.HashSet;
import java.util.Set;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;

public class DataAccessMonitor {
    private static final String TAG = "GlobalFileMonitor";
    private static boolean isMonitoring = false;
    private static Set<String> monitoredPaths = new HashSet<>();
    private static Set<String> ignoredPackages = new HashSet<>();

    static {
        // 添加要忽略的系统包
        ignoredPackages.add("java.");
        ignoredPackages.add("android.");
        ignoredPackages.add("dalvik.");
        ignoredPackages.add("com.android.");
        ignoredPackages.add("de.robv.android.xposed.");
        ignoredPackages.add("com.example.assethook.");
    }

    /**
     * 开始全局文件访问监测（只监控.json和.png）
     */
    public static void startGlobalMonitoring() {
        if (isMonitoring) {
            Log.d(TAG, "Global file monitoring already active");
            return;
        }

        try {
            Log.i(TAG, "🚀 Starting global file access monitoring (JSON/PNG only)...");
hookNativeResourceAccess();
            // 1. 监测所有文件读取操作
            hookAllFileReadOperations();

            // 2. 监测文件流操作
            hookFileStreamOperations();

            // 3. 监测随机文件访问
            hookRandomAccessOperations();

            // 4. 监测NIO文件操作
            hookNIOOperations();

            // 5. 监测资源加载操作
            hookResourceLoadingOperations();

            isMonitoring = true;
            Log.i(TAG, "✅ Global file access monitoring started successfully (JSON/PNG only)");

        } catch (Exception e) {
            Log.e(TAG, "❌ Failed to start global file monitoring: " + e.getMessage(), e);
        }
    }

    /**
     * 监测所有文件读取操作
     */
    private static void hookAllFileReadOperations() {
        try {
            // Hook FileInputStream 所有构造函数
            XposedHelpers.findAndHookConstructor("java.io.FileInputStream", 
                null, File.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    File file = (File) param.args[0];
                    if (file != null) {
                        logFileAccess("FileInputStream", file.getAbsolutePath(), "READ");
                    }
                }
            });

            XposedHelpers.findAndHookConstructor("java.io.FileInputStream", 
                null, String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    String filePath = (String) param.args[0];
                    if (filePath != null) {
                        logFileAccess("FileInputStream", filePath, "READ");
                    }
                }
            });

            Log.d(TAG, "✅ FileInputStream hooks set");
        } catch (Exception e) {
            Log.e(TAG, "❌ Failed to hook FileInputStream: " + e.getMessage());
        }
    }

    /**
     * 监测文件流操作
     */
    private static void hookFileStreamOperations() {
        try {
            // Hook FileOutputStream
            XposedHelpers.findAndHookConstructor("java.io.FileOutputStream", 
                null, File.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    File file = (File) param.args[0];
                    if (file != null) {
                        logFileAccess("FileOutputStream", file.getAbsolutePath(), "WRITE");
                    }
                }
            });

            XposedHelpers.findAndHookConstructor("java.io.FileOutputStream", 
                null, String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    String filePath = (String) param.args[0];
                    if (filePath != null) {
                        logFileAccess("FileOutputStream", filePath, "WRITE");
                    }
                }
            });

            Log.d(TAG, "✅ FileOutputStream hooks set");
        } catch (Exception e) {
            Log.e(TAG, "❌ Failed to hook FileOutputStream: " + e.getMessage());
        }
    }

    /**
     * 监测随机文件访问
     */
    private static void hookRandomAccessOperations() {
        try {
            // Hook RandomAccessFile
            XposedHelpers.findAndHookConstructor("java.io.RandomAccessFile", 
                null, File.class, String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    File file = (File) param.args[0];
                    String mode = (String) param.args[1];
                    if (file != null) {
                        logFileAccess("RandomAccessFile", file.getAbsolutePath(), mode);
                    }
                }
            });

            XposedHelpers.findAndHookConstructor("java.io.RandomAccessFile", 
                null, String.class, String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    String filePath = (String) param.args[0];
                    String mode = (String) param.args[1];
                    if (filePath != null) {
                        logFileAccess("RandomAccessFile", filePath, mode);
                    }
                }
            });

            Log.d(TAG, "✅ RandomAccessFile hooks set");
        } catch (Exception e) {
            Log.e(TAG, "❌ Failed to hook RandomAccessFile: " + e.getMessage());
        }
    }

    /**
     * 监测NIO文件操作
     */
    private static void hookNIOOperations() {
        try {
            // Hook FileChannel.open
            XposedHelpers.findAndHookMethod("java.nio.channels.FileChannel", 
                null, "open", java.nio.file.Path.class, java.nio.file.OpenOption[].class, 
                new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    java.nio.file.Path path = (java.nio.file.Path) param.args[0];
                    if (path != null) {
                        logFileAccess("FileChannel.open", path.toString(), "NIO");
                    }
                }
            });

            Log.d(TAG, "✅ NIO FileChannel hooks set");
        } catch (Exception e) {
            Log.e(TAG, "❌ Failed to hook NIO operations: " + e.getMessage());
        }
    }

    /**
     * 监测资源加载操作
     */
    private static void hookResourceLoadingOperations() {
        try {
            // Hook BitmapFactory - PNG图片加载
            XposedHelpers.findAndHookMethod("android.graphics.BitmapFactory", 
                null, "decodeFile", String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    String filePath = (String) param.args[0];
                    if (filePath != null && isTargetFileType(filePath)) {
                        logFileAccess("BitmapFactory.decodeFile", filePath, "IMAGE_LOAD");
                    }
                }
            });

            XposedHelpers.findAndHookMethod("android.graphics.BitmapFactory", 
                null, "decodeStream", java.io.InputStream.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    // 对于InputStream，我们无法直接获取文件路径，但可以记录调用栈
                    logFileAccess("BitmapFactory.decodeStream", "InputStream", "IMAGE_LOAD");
                }
            });

            // Hook BitmapFactory with options
            XposedHelpers.findAndHookMethod("android.graphics.BitmapFactory", 
                null, "decodeFile", String.class, 
                android.graphics.BitmapFactory.Options.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    String filePath = (String) param.args[0];
                    if (filePath != null && isTargetFileType(filePath)) {
                        logFileAccess("BitmapFactory.decodeFile(options)", filePath, "IMAGE_LOAD");
                    }
                }
            });

            Log.d(TAG, "✅ Resource loading hooks set");
        } catch (Exception e) {
            Log.e(TAG, "❌ Failed to hook resource loading: " + e.getMessage());
        }
    }

    /**
     * 记录文件访问日志（只记录.json和.png）
     */
    private static void logFileAccess(String operation, String filePath, String accessType) {
        try {
            // 只监控.json和.png文件，其他跳过
            if (!isTargetFileType(filePath)) {
                return;
            }

            // 过滤掉一些不必要的系统文件
            if (shouldIgnoreFile(filePath)) {
                return;
            }

            // 获取调用栈信息
            String callerInfo = getCallerInfo();
            
            // 构建日志消息
            String message = String.format("📁 %s | %s | %s | %s", 
                accessType, operation, filePath, callerInfo);

            // 根据文件类型使用不同的日志级别
            if (filePath.contains("cubemap") || filePath.contains("overworld")) {
                Log.w(TAG, "🎯 " + message);
            } else {
                Log.i(TAG, message);
            }

            // 记录到监控路径集合
            monitoredPaths.add(filePath);

        } catch (Exception e) {
            Log.e(TAG, "Error logging file access: " + e.getMessage());
        }
    }

    /**
     * 判断是否为要监控的目标文件类型（只监控.json和.png）
     */
    private static boolean isTargetFileType(String filePath) {
        if (filePath == null) return false;
        
        // 只监控.json和.png文件
        return filePath.endsWith(".json") || filePath.endsWith(".png");
    }

    /**
     * 判断是否应该忽略该文件
     */
    private static boolean shouldIgnoreFile(String filePath) {
        if (filePath == null) return true;
        
        // 忽略一些系统文件
        if (filePath.contains("/dev/") ||
            filePath.contains("/proc/") ||
            filePath.contains("/sys/") ||
            filePath.contains("/system/") ||
            filePath.contains("/vendor/") ||
            filePath.contains("/cache/") ||
            filePath.startsWith("/apex/")) {
            return true;
        }
        
        // 忽略一些临时文件
        if (filePath.endsWith(".tmp") || 
            filePath.contains(".tmp.") ||
            filePath.contains("temp")) {
            return true;
        }
        
        return false;
    }

    /**
     * 获取调用者信息
     */
    private static String getCallerInfo() {
        try {
            StackTraceElement[] stackTrace = Thread.currentThread().getStackTrace();
            
            // 跳过监控类自身的栈帧
            for (int i = 4; i < Math.min(stackTrace.length, 12); i++) {
                StackTraceElement element = stackTrace[i];
                String className = element.getClassName();
                
                // 跳过系统类和监控类
                if (shouldIgnoreClass(className)) {
                    continue;
                }
                
                // 提取简化的类名和方法名
                String simpleClassName = className.substring(className.lastIndexOf('.') + 1);
                return String.format("%s.%s(L:%d)", 
                    simpleClassName, element.getMethodName(), element.getLineNumber());
            }
            
            return "Unknown";
        } catch (Exception e) {
            return "Error getting caller info";
        }
    }

    /**
     * 判断是否应该忽略该类
     */
    private static boolean shouldIgnoreClass(String className) {
        if (className == null) return true;
        
        for (String ignored : ignoredPackages) {
            if (className.startsWith(ignored)) {
                return true;
            }
        }
        
        return false;
    }

    /**
     * 获取监控到的文件路径统计
     */
    public static void printMonitoringSummary() {
        Log.i(TAG, "=== 📊 JSON/PNG文件访问监控统计 ===");
        Log.i(TAG, "监控到的JSON/PNG文件数量: " + monitoredPaths.size());
        
        // 按文件类型分类统计
        int jsonCount = 0;
        int pngCount = 0;
        
        for (String path : monitoredPaths) {
            if (path.endsWith(".json")) {
                jsonCount++;
            } else if (path.endsWith(".png")) {
                pngCount++;
            }
        }
        
        Log.i(TAG, "JSON文件: " + jsonCount + " 个");
        Log.i(TAG, "PNG文件: " + pngCount + " 个");
        
        // 按目录分类统计
        java.util.Map<String, Integer> dirStats = new java.util.HashMap<>();
        for (String path : monitoredPaths) {
            String dir = getParentDirectory(path);
            dirStats.put(dir, dirStats.getOrDefault(dir, 0) + 1);
        }
        
        Log.i(TAG, "按目录分布:");
        for (java.util.Map.Entry<String, Integer> entry : dirStats.entrySet()) {
            Log.i(TAG, "  " + entry.getKey() + ": " + entry.getValue() + " 个文件");
        }
        
        // 显示所有监控到的文件
        Log.i(TAG, "监控到的所有JSON/PNG文件:");
        for (String path : monitoredPaths) {
            String fileType = path.endsWith(".json") ? "JSON" : "PNG";
            Log.i(TAG, "  [" + fileType + "] " + path);
        }
    }

    /**
     * 获取父目录
     */
    private static String getParentDirectory(String filePath) {
        if (filePath == null) return "Unknown";
        int lastSlash = filePath.lastIndexOf('/');
        return lastSlash > 0 ? filePath.substring(0, lastSlash) : filePath;
    }

    /**
     * 停止监控
     */
    public static void stopMonitoring() {
        isMonitoring = false;
        monitoredPaths.clear();
        Log.i(TAG, "🛑 Global file monitoring stopped");
    }

    /**
     * 检查监控状态
     */
    public static boolean isMonitoring() {
        return isMonitoring;
    }

    /**
     * 添加要监控的特定路径
     */
    public static void addMonitoredPath(String path) {
        if (isTargetFileType(path)) {
            monitoredPaths.add(path);
        }
    }

    /**
     * 清空监控路径
     */
    public static void clearMonitoredPaths() {
        monitoredPaths.clear();
    }

    /**
     * 获取监控到的所有PNG文件
     */
    public static Set<String> getMonitoredPngFiles() {
        Set<String> pngFiles = new HashSet<>();
        for (String path : monitoredPaths) {
            if (path.endsWith(".png")) {
                pngFiles.add(path);
            }
        }
        return pngFiles;
    }

    /**
     * 获取监控到的所有JSON文件
     */
    public static Set<String> getMonitoredJsonFiles() {
        Set<String> jsonFiles = new HashSet<>();
        for (String path : monitoredPaths) {
            if (path.endsWith(".json")) {
                jsonFiles.add(path);
            }
        }
        return jsonFiles;
    }

    /**
     * 检查是否监控到特定的cubemap文件
     */
    public static boolean hasMonitoredCubemapFile() {
        for (String path : monitoredPaths) {
            if (path.contains("cubemap") && path.endsWith(".png")) {
                return true;
            }
        }
        return false;
    }

    /**
     * 获取监控到的cubemap文件列表
     */
    public static Set<String> getMonitoredCubemapFiles() {
        Set<String> cubemapFiles = new HashSet<>();
        for (String path : monitoredPaths) {
            if (path.contains("cubemap") && path.endsWith(".png")) {
                cubemapFiles.add(path);
            }
        }
        return cubemapFiles;
    }
    // 监测JNI原生调用
private static void hookNativeResourceAccess() {
    try {
        // Hook 所有JNI调用的native方法（通过监测包含"native"关键字的方法）
        // 这需要更复杂的实现，但我们可以监测常见的资源加载模式
        
        // Hook OpenGL纹理加载
        XposedHelpers.findAndHookMethod("android.opengl.GLUtils", 
            null, "texImage2D", int.class, int.class, 
            android.graphics.Bitmap.class, int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                Log.i(TAG, "🎮 OpenGL纹理加载: GLUtils.texImage2D");
               // printDetailedStackTrace();
            }
        });

        // Hook GLES纹理加载
        try {
            Class<?> glesClass = Class.forName("android.opengl.GLES30");
            XposedHelpers.findAndHookMethod(glesClass, "glTexImage2D", 
                int.class, int.class, int.class, int.class, int.class, 
                int.class, int.class, int.class, java.nio.Buffer.class, 
                new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    Log.i(TAG, "🎮 GLES纹理数据加载");
                }
            });
        } catch (Exception e) {
            // GLES20/GLES30可能不存在，忽略
        }

        Log.d(TAG, "✅ Native resource access hooks set");
    } catch (Exception e) {
        Log.e(TAG, "❌ Failed to hook native resource access: " + e.getMessage());
    }
}
}