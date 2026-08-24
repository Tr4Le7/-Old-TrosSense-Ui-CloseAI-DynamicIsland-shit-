#include <jni.h>
#include <string>
#include <android/log.h>
#include <vector>
#include <sstream>
#include <iomanip>

#define LOG_TAG "SignatureCheck"
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

// 预期的签名哈希值
static const std::vector<std::string> EXPECTED_SHA1_HASHES = {
    "d2588798197a447e9f0a1d351eaed434269f0b39",
    "d2:58:87:98:19:7a:44:7e:9f:0a:1d:35:1e:ae:d4:34:26:9f:0b:39"
};

static const std::vector<std::string> EXPECTED_SHA256_HASHES = {
    "1ff37044de2e47e7f6e5adc022d992d3e2581fbeea406d61ef74e331e74b948f",
    "1f:f3:70:44:de:2e:47:e7:f6:e5:ad:c0:22:d9:92:d3:e2:58:1f:be:ea:40:6d:61:ef:74:e3:31:e7:4b:94:8f"
};

// 移除字符串中的冒号并转换为小写
std::string normalizeHash(const std::string& hash) {
    std::string result;
    for (char c : hash) {
        if (c != ':') {
            result += std::tolower(c);
        }
    }
    return result;
}

// 使用Java的加密功能（通过JNI调用）
extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_xposedfloatingwindow_HookInit_verifySignatures(
        JNIEnv *env,
        jclass clazz,
        jobjectArray signatures) {
    
    // 获取Java的MessageDigest类
    jclass messageDigestClass = env->FindClass("java/security/MessageDigest");
    if (messageDigestClass == NULL) {
        LOGE("Failed to find MessageDigest class");
        return JNI_FALSE;
    }
    
    // 获取getInstance方法
    jmethodID getInstanceMethod = env->GetStaticMethodID(messageDigestClass, "getInstance", "(Ljava/lang/String;)Ljava/security/MessageDigest;");
    jmethodID digestMethod = env->GetMethodID(messageDigestClass, "digest", "([B)[B");
    
    if (getInstanceMethod == NULL || digestMethod == NULL) {
        LOGE("Failed to get MessageDigest methods");
        return JNI_FALSE;
    }
    
    // 获取签名数组
    jsize signaturesCount = env->GetArrayLength(signatures);
    if (signaturesCount == 0) {
        LOGE("No signatures found");
        return JNI_FALSE;
    }
    
    LOGD("Starting signature verification with %d signatures", signaturesCount);
    
    // 遍历所有签名
    for (jsize i = 0; i < signaturesCount; i++) {
        jbyteArray signatureArray = (jbyteArray)env->GetObjectArrayElement(signatures, i);
        jsize signatureLength = env->GetArrayLength(signatureArray);
        jbyte* signatureBytes = env->GetByteArrayElements(signatureArray, NULL);
        
        if (signatureBytes == NULL) {
            LOGE("Failed to get signature bytes");
            continue;
        }
        
        LOGD("Processing signature %d, length: %d", i + 1, signatureLength);
        
        // 创建Java的byte数组
        jbyteArray javaSignatureArray = env->NewByteArray(signatureLength);
        env->SetByteArrayRegion(javaSignatureArray, 0, signatureLength, signatureBytes);
        
        // 计算SHA1
        jstring sha1Algorithm = env->NewStringUTF("SHA-1");
        jobject sha1Digest = env->CallStaticObjectMethod(messageDigestClass, getInstanceMethod, sha1Algorithm);
        jbyteArray sha1Result = (jbyteArray)env->CallObjectMethod(sha1Digest, digestMethod, javaSignatureArray);
        
        // 计算SHA256
        jstring sha256Algorithm = env->NewStringUTF("SHA-256");
        jobject sha256Digest = env->CallStaticObjectMethod(messageDigestClass, getInstanceMethod, sha256Algorithm);
        jbyteArray sha256Result = (jbyteArray)env->CallObjectMethod(sha256Digest, digestMethod, javaSignatureArray);
        
        // 转换为十六进制字符串
        jclass integerClass = env->FindClass("java/lang/Integer");
        jmethodID toHexStringMethod = env->GetStaticMethodID(integerClass, "toHexString", "(I)Ljava/lang/String;");
        
        // SHA1哈希字符串
        jsize sha1Length = env->GetArrayLength(sha1Result);
        jbyte* sha1Bytes = env->GetByteArrayElements(sha1Result, NULL);
        std::string sha1Hash;
        for (jsize j = 0; j < sha1Length; j++) {
            jint byteValue = sha1Bytes[j] & 0xFF;
            jstring hexPart = (jstring)env->CallStaticObjectMethod(integerClass, toHexStringMethod, byteValue);
            const char* hexChars = env->GetStringUTFChars(hexPart, NULL);
            if (strlen(hexChars) == 1) {
                sha1Hash += "0";
            }
            sha1Hash += hexChars;
            env->ReleaseStringUTFChars(hexPart, hexChars);
        }
        
        // SHA256哈希字符串
        jsize sha256Length = env->GetArrayLength(sha256Result);
        jbyte* sha256Bytes = env->GetByteArrayElements(sha256Result, NULL);
        std::string sha256Hash;
        for (jsize j = 0; j < sha256Length; j++) {
            jint byteValue = sha256Bytes[j] & 0xFF;
            jstring hexPart = (jstring)env->CallStaticObjectMethod(integerClass, toHexStringMethod, byteValue);
            const char* hexChars = env->GetStringUTFChars(hexPart, NULL);
            if (strlen(hexChars) == 1) {
                sha256Hash += "0";
            }
            sha256Hash += hexChars;
            env->ReleaseStringUTFChars(hexPart, hexChars);
        }
        
        LOGD("Calculated SHA1: %s", sha1Hash.c_str());
        LOGD("Calculated SHA256: %s", sha256Hash.c_str());
        
        // 检查是否匹配
        auto checkMatch = [](const std::string& calculated, const std::vector<std::string>& expected) {
            std::string normalizedCalculated = calculated;
            for (const auto& expectedHash : expected) {
                std::string normalizedExpected;
                for (char c : expectedHash) {
                    if (c != ':') {
                        normalizedExpected += std::tolower(c);
                    }
                }
                if (normalizedCalculated == normalizedExpected) {
                    return true;
                }
            }
            return false;
        };
        
        bool sha1Match = checkMatch(sha1Hash, EXPECTED_SHA1_HASHES);
        bool sha256Match = checkMatch(sha256Hash, EXPECTED_SHA256_HASHES);
        
        // 释放资源
        env->ReleaseByteArrayElements(signatureArray, signatureBytes, JNI_ABORT);
        env->ReleaseByteArrayElements(sha1Result, sha1Bytes, JNI_ABORT);
        env->ReleaseByteArrayElements(sha256Result, sha256Bytes, JNI_ABORT);
        
        if (sha1Match || sha256Match) {
            LOGD("Signature verification successful");
            return JNI_TRUE;
        }
    }
    
    LOGE("No matching signature found");
    return JNI_FALSE;
}