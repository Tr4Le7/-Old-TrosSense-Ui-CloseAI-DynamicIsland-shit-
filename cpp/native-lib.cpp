#include <unistd.h>
#include <fcntl.h>
#include <dirent.h>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <string>
#include <fstream>
#include <jni.h>
#include <android/log.h>
#include <vector>
#include <sys/mman.h>
#include <algorithm>
#include <unordered_set>
#include <unordered_map>
#include <functional>

#define LOG_TAG "MemorySearcher"
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)

typedef char PACKAGENAME;

int handle;
int ipid = -1;

inline int getPID(const char *packageName) {
    int id = -1;
    DIR *dir = opendir("/proc");
    if (!dir) return -1;

    struct dirent *entry;
    char filename[64];
    char cmdline[64];
    
    while ((entry = readdir(dir)) != NULL) {
        id = atoi(entry->d_name);
        if (id > 0) {
            snprintf(filename, sizeof(filename), "/proc/%d/cmdline", id);
            FILE *fp = fopen(filename, "r");
            if (fp) {
                fgets(cmdline, sizeof(cmdline), fp);
                fclose(fp);
                if (strcmp(packageName, cmdline) == 0) {
                    closedir(dir);
                    return id;
                }
            }
        }
    }
    closedir(dir);
    return -1;
}

// 获取内存段信息
struct MemoryRegion {
    long start;
    long end;
    char permissions[8];
    long offset;
    char device[16];
    long inode;
    char pathname[256];
    
    bool contains(long address) const {
        return address >= start && address < end;
    }
    
    bool isReadable() const {
        return strstr(permissions, "r") != nullptr;
    }
    
    bool isWritable() const {
        return strstr(permissions, "w") != nullptr;
    }
};

std::vector<MemoryRegion> getMemoryRegions(int pid) {
    std::vector<MemoryRegion> regions;
    char filename[64];
    snprintf(filename, sizeof(filename), "/proc/%d/maps", pid);
    
    FILE *fp = fopen(filename, "r");
    if (!fp) return regions;
    
    char line[1024];
    while (fgets(line, sizeof(line), fp)) {
        MemoryRegion region;
        char perms[8], device[16], pathname[256];
        
        int result = sscanf(line, "%lx-%lx %7s %lx %15s %ld %255s",
                          &region.start, &region.end, perms,
                          &region.offset, device, &region.inode, pathname);
        
        if (result >= 6) {
            strncpy(region.permissions, perms, sizeof(region.permissions));
            strncpy(region.device, device, sizeof(region.device));
            if (result == 7) {
                strncpy(region.pathname, pathname, sizeof(region.pathname));
            } else {
                region.pathname[0] = '\0';
            }
            regions.push_back(region);
        }
    }
    
    fclose(fp);
    return regions;
}

// 存储找到的地址信息
struct FoundAddress {
    long address;
    MemoryRegion region;
    float value1;
    float value2;
    std::vector<long> pointerChain; // 指针链
};

std::vector<FoundAddress> foundAddresses;
std::unordered_set<long> modifiedAddresses;

// 读取进程内存
bool readMemory(long address, void* buffer, size_t size) {
    if (handle == -1) return false;
    ssize_t result = pread64(handle, buffer, size, address);
    return result == static_cast<ssize_t>(size);
}

// 获取指针指向的值
long getPointerValue(long address) {
    long value = 0;
    if (readMemory(address, &value, sizeof(value))) {
        return value;
    }
    return 0;
}

// 构建指针链
std::vector<long> buildPointerChain(long target_address, const std::vector<MemoryRegion>& regions, int max_depth = 8) {
    std::vector<long> chain;
    std::unordered_set<long> visited;
    
    long current_address = target_address;
    int depth = 0;
    
    chain.push_back(current_address);
    
    while (depth < max_depth) {
        bool found_pointer = false;
        
        // 在所有可读内存区域中搜索指向当前地址的指针
        for (const auto& region : regions) {
            if (!region.isReadable()) continue;
            
            const long BUFFER_SIZE = 4096;
            char buffer[BUFFER_SIZE];
            long bytes_read = 0;
            long region_size = region.end - region.start;
            
            while (bytes_read < region_size) {
                long read_size = std::min(BUFFER_SIZE, region_size - bytes_read);
                long address = region.start + bytes_read;
                
                if (readMemory(address, buffer, read_size)) {
                    // 在缓冲区中搜索指向当前地址的指针
                    for (long i = 0; i <= read_size - sizeof(long); i++) {
                        long* current_ptr = reinterpret_cast<long*>(buffer + i);
                        if (*current_ptr == current_address) {
                            long pointer_address = address + i;
                            
                            // 避免循环引用
                            if (visited.find(pointer_address) != visited.end()) {
                                continue;
                            }
                            visited.insert(pointer_address);
                            
                            chain.push_back(pointer_address);
                            current_address = pointer_address;
                            found_pointer = true;
                            depth++;
                            break;
                        }
                    }
                }
                if (found_pointer) break;
                bytes_read += read_size;
            }
            if (found_pointer) break;
        }
        
        if (!found_pointer) break;
    }
    
    return chain;
}

// 打印指针链
void printPointerChain(const std::vector<long>& chain, const std::vector<MemoryRegion>& regions) {
    LOGD("=== Pointer Chain (Length: %d) ===", chain.size());
    
    for (int i = chain.size() - 1; i >= 0; i--) {
        long address = chain[i];
        
        // 查找地址所在的内存区域
        const char* region_name = "unknown";
        for (const auto& region : regions) {
            if (region.contains(address)) {
                region_name = region.pathname;
                break;
            }
        }
        
        if (i == chain.size() - 1) {
            LOGD("Root Pointer: 0x%lx [%s]", address, region_name);
        } else if (i == 0) {
            LOGD("Target Address: 0x%lx [%s]", address, region_name);
        } else {
            LOGD("Level %d: 0x%lx -> 0x%lx [%s]", 
                 chain.size() - i - 1, address, chain[i-1], region_name);
        }
    }
    
    LOGD("=== End of Pointer Chain ===");
}

// 第一阶段：搜索0.6和1.8的值对，只关注[anon:libc_malloc]
void searchMemoryForValues() {
    ipid = getPID("com.netease.x19");
    if (ipid == -1) {
        LOGD("Process not found");
        return;
    }

    char mem_path[64];
    snprintf(mem_path, sizeof(mem_path), "/proc/%d/mem", ipid);
    handle = open(mem_path, O_RDONLY);
    if (handle == -1) {
        LOGD("Failed to open memory");
        return;
    }

    // 获取所有内存段
    std::vector<MemoryRegion> all_regions = getMemoryRegions(ipid);
    LOGD("Found %d memory regions", all_regions.size());

    // 要搜索的值
    float target1 = 0.6f;
    float target2 = 1.8f;
    const int BUFFER_SIZE = 4096;
    char buffer[BUFFER_SIZE];

    for (const auto& region : all_regions) {
        // 只搜索可读的内存段
        if (!region.isReadable()) {
            continue;
        }

        // 只处理[anon:libc_malloc]，其他内存段跳过
        bool isTargetSegment = (strstr(region.pathname, "[anon:libc_malloc]") != nullptr);
        
        // 如果不是目标内存段，直接跳过
        if (!isTargetSegment) {
            continue;
        }

        long region_size = region.end - region.start;
        long bytes_read = 0;

        LOGD("Searching target segment: %s (0x%lx-0x%lx)", 
             region.pathname, region.start, region.end);

        while (bytes_read < region_size) {
            long read_size = std::min((long)BUFFER_SIZE, region_size - bytes_read);
            long address = region.start + bytes_read;

            ssize_t result = pread64(handle, buffer, read_size, address);
            if (result <= 0) {
                break;
            }

            // 在缓冲区中搜索目标值
            for (ssize_t i = 0; i <= result - sizeof(float) * 2; i++) {
                float* current_float = reinterpret_cast<float*>(buffer + i);
                
                // 检查是否匹配目标值对
                if ((current_float[0] == target1 && current_float[1] == target2) ||
                    (current_float[0] == target2 && current_float[1] == target1)) {
                    
                    long found_address = address + i;
                    long offset = found_address - region.start;
                    
                    FoundAddress found;
                    found.address = found_address;
                    found.region = region;
                    found.value1 = current_float[0];
                    found.value2 = current_float[1];
                    
                    // 构建指针链
                    found.pointerChain = buildPointerChain(found_address, all_regions);
                    
                    foundAddresses.push_back(found);
                    
                    LOGD("Found values at address: 0x%lx", found_address);
                    LOGD("Memory region: %s", region.pathname);
                    LOGD("Base address: 0x%lx, Offset: 0x%lx", region.start, offset);
                    LOGD("Values: %.1f, %.1f", current_float[0], current_float[1]);
                    
                    // 打印指针链
                    printPointerChain(found.pointerChain, all_regions);
                }
            }

            bytes_read += result;
        }
    }

    close(handle);
    LOGD("First stage search completed. Found %d address pairs in [anon:libc_malloc]", foundAddresses.size());
}

// 第二阶段：在找到的地址附近搜索0.6并修改为5，只处理目标内存段
void searchAndModifyValues() {
    if (foundAddresses.empty()) {
        LOGD("No addresses found in target segment");
        return;
    }

    char mem_path[64];
    snprintf(mem_path, sizeof(mem_path), "/proc/%d/mem", ipid);
    handle = open(mem_path, O_RDWR);
    if (handle == -1) {
        LOGD("Failed to open memory for writing");
        return;
    }

    // 重新获取所有内存区域用于指针链分析
    std::vector<MemoryRegion> all_regions = getMemoryRegions(ipid);

    float target = 0.6f;
    float new_value = 5.0f;
    const int SEARCH_RANGE = 0x1000; // 搜索范围：4KB
    const int BUFFER_SIZE = 8192;
    char buffer[BUFFER_SIZE];

    LOGD("Starting second stage search and modification in [anon:libc_malloc] only");

    int totalModified = 0;

    // 处理目标内存段中的地址
    for (const auto& found : foundAddresses) {
        long search_start = std::max(found.address - SEARCH_RANGE, found.region.start);
        long search_end = std::min(found.address + SEARCH_RANGE, found.region.end);
        long search_size = search_end - search_start;

        if (search_size <= 0) {
            continue;
        }

        LOGD("Searching TARGET SEGMENT around address 0x%lx in range 0x%lx-0x%lx", 
             found.address, search_start, search_end);

        long bytes_read = 0;
        while (bytes_read < search_size) {
            long read_size = std::min((long)BUFFER_SIZE, search_size - bytes_read);
            long address = search_start + bytes_read;

            ssize_t result = pread64(handle, buffer, read_size, address);
            if (result <= 0) {
                break;
            }

            // 搜索0.6的值
            for (ssize_t i = 0; i <= result - sizeof(float); i++) {
                float* current_float = reinterpret_cast<float*>(buffer + i);
                
                if (*current_float == target) {
                    long target_address = address + i;
                    
                    // 检查是否已经修改过这个地址
                    if (modifiedAddresses.find(target_address) != modifiedAddresses.end()) {
                        continue;
                    }
                    modifiedAddresses.insert(target_address);
                    
                    long offset = target_address - found.region.start;
                    
                    LOGD("TARGET SEGMENT - Found 0.6 at address: 0x%lx", target_address);
                    LOGD("Memory region: %s", found.region.pathname);
                    LOGD("Base address: 0x%lx, Offset: 0x%lx", found.region.start, offset);
                    LOGD("Original value: %.1f", *current_float);
                    
                    // 构建并打印这个值的指针链
                    std::vector<long> pointerChain = buildPointerChain(target_address, all_regions);
                    printPointerChain(pointerChain, all_regions);
                    
                    // 修改值为5.0
                    ssize_t write_result = pwrite64(handle, &new_value, sizeof(float), target_address);
                    if (write_result == sizeof(float)) {
                        LOGD("Successfully modified value to: %.1f", new_value);
                        
                        // 验证修改是否成功
                        float verify_value;
                        pread64(handle, &verify_value, sizeof(float), target_address);
                        LOGD("Verified value: %.1f", verify_value);
                        
                        totalModified++;
                    } else {
                        LOGD("Failed to modify value");
                    }
                }
            }

            bytes_read += result;
        }
    }

    close(handle);
    LOGD("Modification completed. Total modified in target segment: %d", totalModified);
}

// 主函数：执行两阶段搜索和修改
void performMemorySearchAndModify() {
    LOGD("Starting first stage: searching for 0.6 and 1.8 value pairs in [anon:libc_malloc] only");
    searchMemoryForValues();
    
    LOGD("Starting second stage: searching for 0.6 values and modifying to 5 in [anon:libc_malloc] only");
    searchAndModifyValues();
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_xposedfloatingwindow_TestUi_native2(JNIEnv *env, jobject thiz) {
    LOGD("Starting memory search and modification focused only on [anon:libc_malloc]");
    performMemorySearchAndModify();
    return JNI_TRUE;
}

// 可选：保留main函数用于测试
int main(int argc, char **argv) {
    (void)argc;
    (void)argv;
    LOGD("Starting from main");
    performMemorySearchAndModify();
    return 0;
}