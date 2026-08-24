#ifndef POINT_CHAINER_H
#define POINT_CHAINER_H

#include <cstdint>
#include <string>

// ARM64标签清除掩码
constexpr uint64_t TAG_CLEAN_MASK = 0x0000FFFFFFFFFFFFULL;

class PointChainer {
public:
    // 构造函数，可选模块名
    PointChainer(const char* module_name = nullptr);
    
    // 设置模块名
    void set_module_name(const char* module_name);
    
    // 获取BSS基址
    uint64_t get_bss_base();
    
    // 直接读取指针
    uint64_t read_ptr(uint64_t address);
    
    // 读取32位值
    uint32_t read_uint32(uint64_t address);
    
    // 读取64位值
    uint64_t read_uint64(uint64_t address);
    
    // 读取float值
    float read_float(uint64_t address);
    
    // 清理地址（清除ARM64标签）
    static uint64_t sanitize_address(uint64_t address);
    
    // 验证地址有效性
    static bool is_valid_address(uint64_t address);
    
private:
    std::string module_name_;
    
    // 从maps文件获取BSS段地址
    uint64_t get_bss_base_from_maps();
};

#endif // POINT_CHAINER_H