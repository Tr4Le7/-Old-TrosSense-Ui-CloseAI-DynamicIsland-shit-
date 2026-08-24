package com.example.xposedfloatingwindow;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.util.Log;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.regex.Pattern;

public class Check {
    
    private static final String TAG = "AppVerification";
    private static final String TARGET_PACKAGE = "com.netease.x19";
    private static final String EXPECTED_VERSION_CONTENT = "{\"version\":\"release-v1.15.0.4\",\"svnVer\":\"155174\",\"isOversea\":false,\"taskId\":\"g79_dxln0956_20251120062409_s7sA8\"}";
    private static final String EXPECTED_SO_NAME = "libandroidmainruns.so";
    private static final long EXPECTED_SO_SIZE = 706 * 1024 + 51; // 706.05KB = 706*1024 + 51 bytes
    private static final long SIZE_TOLERANCE = 1024; // 1KB误差范围
    
    /**
     * 验证目标应用是否正确
     */
    public static boolean verifyTargetApp(Context context) {
        return verifyTargetAppDetailed(context).allVerified;
    }
    
    /**
     * 获取详细的验证结果
     */
    public static VerificationResult verifyTargetAppDetailed(Context context) {
        VerificationResult result = new VerificationResult();
        
        try {
            Log.d(TAG, "开始应用完整性验证...");
            
            // 检查1: 验证包名
            result.packageNameVerified = verifyPackageName(context);
            Log.d(TAG, "包名验证结果: " + result.packageNameVerified);
            if (!result.packageNameVerified) {
                result.error = "包名验证失败";
                Log.e(TAG, "包名验证失败");
                return result;
            }
            
            // 检查2: 验证版本文件
            result.versionFileVerified = verifyVersionFile(context);
            Log.d(TAG, "版本文件验证结果: " + result.versionFileVerified);
            if (!result.versionFileVerified) {
                result.error = "版本文件验证失败";
                Log.e(TAG, "版本文件验证失败");
                return result;
            }
            
            // 检查3: 验证so文件
            result.soFileVerified = verifySoFileViaProc();
            Log.d(TAG, "SO文件验证结果: " + result.soFileVerified);
            if (!result.soFileVerified) {
                result.error = "SO文件验证失败";
                Log.e(TAG, "SO文件验证失败");
                return result;
            }
            
            result.allVerified = true;
            Log.d(TAG, "所有验证通过！");
            
        } catch (Exception e) {
            result.error = "验证过程中发生异常: " + e.getMessage();
            Log.e(TAG, "验证异常: " + e.getMessage(), e);
        }
        
        return result;
    }
    
    /**
     * 验证包名是否正确
     */
    private static boolean verifyPackageName(Context context) {
        try {
            String packageName = context.getPackageName();
            Log.d(TAG, "当前包名: " + packageName + ", 目标包名: " + TARGET_PACKAGE);
            boolean result = TARGET_PACKAGE.equals(packageName);
            Log.d(TAG, "包名验证: " + result);
            return result;
        } catch (Exception e) {
            Log.e(TAG, "包名验证异常: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * 验证版本文件内容
     */
    private static boolean verifyVersionFile(Context context) {
        BufferedReader reader = null;
        try {
            Log.d(TAG, "开始验证版本文件...");
            
            // 直接使用当前Context的assets
            InputStream inputStream = context.getAssets().open("__version");
            reader = new BufferedReader(new InputStreamReader(inputStream));
            
            StringBuilder content = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line);
            }
            
            // 比对文件内容
            String actualContent = content.toString().trim();
            Log.d(TAG, "实际版本内容: " + actualContent);
            Log.d(TAG, "期望版本内容: " + EXPECTED_VERSION_CONTENT);
            
            boolean result = EXPECTED_VERSION_CONTENT.equals(actualContent);
            Log.d(TAG, "版本文件验证: " + result);
            return result;
            
        } catch (Exception e) {
            Log.e(TAG, "版本文件验证异常: " + e.getMessage());
            return false;
        } finally {
            try {
                if (reader != null) {
                    reader.close();
                }
            } catch (Exception e) {
                Log.e(TAG, "关闭文件流异常: " + e.getMessage());
            }
        }
    }
    
    /**
     * 通过/proc/self/maps验证so文件
     */
    private static boolean verifySoFileViaProc() {
        BufferedReader reader = null;
        try {
            Log.d(TAG, "开始通过/proc/self/maps验证SO文件...");
            
            File mapsFile = new File("/proc/self/maps");
            Log.d(TAG, "maps文件存在: " + mapsFile.exists() + ", 可读: " + mapsFile.canRead());
            
            if (!mapsFile.exists() || !mapsFile.canRead()) {
                Log.e(TAG, "无法读取/proc/self/maps文件");
                return false;
            }
            
            reader = new BufferedReader(new FileReader(mapsFile));
            String line;
            Pattern soPattern = Pattern.compile(".*" + EXPECTED_SO_NAME + ".*");
            int lineCount = 0;
            boolean foundSo = false;
            
            while ((line = reader.readLine()) != null) {
                lineCount++;
                if (soPattern.matcher(line).matches()) {
                    Log.d(TAG, "在第 " + lineCount + " 行找到SO文件映射: " + line);
                    foundSo = true;
                    
                    // 找到了so文件映射，提取文件路径
                    String[] parts = line.split("\\s+");
                    Log.d(TAG, "maps行分割结果: " + java.util.Arrays.toString(parts));
                    
                    if (parts.length >= 6) {
                        String filePath = parts[5]; // 第6个字段通常是文件路径
                        Log.d(TAG, "提取的文件路径: " + filePath);
                        
                        if (filePath.contains(EXPECTED_SO_NAME)) {
                            boolean sizeValid = verifySoFileSize(filePath);
                            Log.d(TAG, "SO文件大小验证: " + sizeValid);
                            return sizeValid;
                        }
                    }
                }
            }
            
            Log.e(TAG, "在maps文件中未找到SO文件: " + EXPECTED_SO_NAME + ", 总共扫描行数: " + lineCount);
            if (!foundSo) {
                // 尝试备选方案
                Log.d(TAG, "尝试备选方案验证SO文件...");
                return verifySoFileViaNativeLib();
            }
            
            return false;
            
        } catch (Exception e) {
            Log.e(TAG, "maps文件验证异常: " + e.getMessage(), e);
            return false;
        } finally {
            try {
                if (reader != null) {
                    reader.close();
                }
            } catch (Exception e) {
                Log.e(TAG, "关闭maps文件异常: " + e.getMessage());
            }
        }
    }
    
    /**
     * 通过nativeLibraryDir验证so文件
     */
    private static boolean verifySoFileViaNativeLib() {
        try {
            Log.d(TAG, "开始通过nativeLibraryDir验证SO文件...");
            
            // 获取应用的native库目录
            ApplicationInfo appInfo = getAppInfo();
            if (appInfo == null) {
                Log.e(TAG, "无法获取ApplicationInfo");
                return false;
            }
            
            String nativeLibDir = appInfo.nativeLibraryDir;
            Log.d(TAG, "nativeLibraryDir: " + nativeLibDir);
            
            if (nativeLibDir != null) {
                File soFile = new File(nativeLibDir, EXPECTED_SO_NAME);
                Log.d(TAG, "检查SO文件: " + soFile.getAbsolutePath() + ", 存在: " + soFile.exists());
                if (soFile.exists()) {
                    return verifySoFileSize(soFile.getAbsolutePath());
                }
            }
            
            // 尝试常见路径
            String packageName = getCurrentPackageName();
            if (packageName != null) {
                String[] commonPaths = {
                    "/data/app/" + packageName + "*/lib/arm64/",
                    "/data/app/" + packageName + "*/lib/arm64-v8a/",
                    "/data/data/" + packageName + "/lib/",
                    "/data/data/" + packageName + "/app_lib/"
                };
                
                for (String pathPattern : commonPaths) {
                    File baseDir = new File(pathPattern.replace("*", ""));
                    Log.d(TAG, "检查常见路径: " + baseDir.getAbsolutePath() + ", 存在: " + baseDir.exists());
                    
                    if (baseDir.exists() && baseDir.isDirectory()) {
                        File parentDir = baseDir.getParentFile();
                        if (parentDir != null) {
                            File[] dirs = parentDir.listFiles();
                            Log.d(TAG, "父目录下子目录数量: " + (dirs != null ? dirs.length : 0));
                            
                            if (dirs != null) {
                                for (File dir : dirs) {
                                    if (dir.getAbsolutePath().contains(packageName)) {
                                        File soFile = new File(dir, "lib/arm64-v8a/" + EXPECTED_SO_NAME);
                                        Log.d(TAG, "检查SO文件: " + soFile.getAbsolutePath() + ", 存在: " + soFile.exists());
                                        if (soFile.exists()) {
                                            return verifySoFileSize(soFile.getAbsolutePath());
                                        }
                                        
                                        // 也检查arm64目录
                                        soFile = new File(dir, "lib/arm64/" + EXPECTED_SO_NAME);
                                        Log.d(TAG, "检查SO文件: " + soFile.getAbsolutePath() + ", 存在: " + soFile.exists());
                                        if (soFile.exists()) {
                                            return verifySoFileSize(soFile.getAbsolutePath());
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            
            Log.e(TAG, "在所有路径中均未找到SO文件");
            return false;
            
        } catch (Exception e) {
            Log.e(TAG, "nativeLibraryDir验证异常: " + e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 验证so文件大小
     */
    private static boolean verifySoFileSize(String filePath) {
        try {
            Log.d(TAG, "开始验证SO文件大小，文件路径: " + filePath);
            
            File soFile = new File(filePath);
            Log.d(TAG, "SO文件存在: " + soFile.exists() + ", 路径: " + soFile.getAbsolutePath());
            
            if (!soFile.exists()) {
                Log.e(TAG, "SO文件不存在: " + filePath);
                return false;
            }
            
            long actualSize = soFile.length();
            long minSize = EXPECTED_SO_SIZE - SIZE_TOLERANCE;
            long maxSize = EXPECTED_SO_SIZE + SIZE_TOLERANCE;
            
            Log.d(TAG, "SO文件实际大小: " + actualSize + " bytes (" + (actualSize / 1024.0) + " KB)");
            Log.d(TAG, "期望大小范围: " + minSize + " - " + maxSize + " bytes");
            Log.d(TAG, "期望基准大小: " + EXPECTED_SO_SIZE + " bytes (" + (EXPECTED_SO_SIZE / 1024.0) + " KB)");
            
            boolean sizeValid = actualSize >= minSize && actualSize <= maxSize;
            Log.d(TAG, "SO文件大小验证结果: " + sizeValid);
            
            return sizeValid;
            
        } catch (Exception e) {
            Log.e(TAG, "SO文件大小验证异常: " + e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 获取当前应用的ApplicationInfo
     */
    private static ApplicationInfo getAppInfo() {
        try {
            Context context = AppContextHolder.getContext();
            if (context != null) {
                return context.getApplicationInfo();
            }
        } catch (Exception e) {
            Log.e(TAG, "获取ApplicationInfo异常: " + e.getMessage());
        }
        return null;
    }
    
    /**
     * 获取当前包名
     */
    private static String getCurrentPackageName() {
        try {
            Context context = AppContextHolder.getContext();
            if (context != null) {
                return context.getPackageName();
            }
        } catch (Exception e) {
            Log.e(TAG, "获取包名异常: " + e.getMessage());
        }
        return null;
    }
    
    /**
     * 验证结果类
     */
    public static class VerificationResult {
        public boolean packageNameVerified = false;
        public boolean versionFileVerified = false;
        public boolean soFileVerified = false;
        public boolean allVerified = false;
        public String error = null;
        
        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== 应用完整性验证结果 ===\n");
            sb.append("总体结果: ").append(allVerified ? "✓ 通过" : "✗ 失败").append("\n");
            sb.append("包名验证: ").append(packageNameVerified ? "✓ 通过" : "✗ 失败").append("\n");
            sb.append("版本文件验证: ").append(versionFileVerified ? "✓ 通过" : "✗ 失败").append("\n");
            sb.append("SO文件验证: ").append(soFileVerified ? "✓ 通过" : "✗ 失败").append("\n");
            if (error != null) {
                sb.append("错误信息: ").append(error).append("\n");
            }
            return sb.toString();
        }
    }
    
    /**
     * Context持有者，用于在HookInit中设置Context
     */
    public static class AppContextHolder {
        private static Context appContext;
        
        public static void setContext(Context context) {
            appContext = context;
        }
        
        public static Context getContext() {
            return appContext;
        }
    }
}