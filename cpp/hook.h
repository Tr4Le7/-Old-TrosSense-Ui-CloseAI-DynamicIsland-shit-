#ifndef HOOK_H
#define HOOK_H

#include <cstdint>
#include <vector>
#include <string>
#include <functional>

// 断点回调函数类型
using BreakpointCallback = std::function<void(uint64_t address, void* context)>;

// 断点信息结构
struct Breakpoint {
    uint64_t address;           // 断点地址
    uint32_t original_insn;     // 原始指令
    bool enabled;               // 是否启用
    BreakpointCallback callback;// 回调函数
    std::string description;    // 描述信息
};

class SoftwareBreakpoint {
public:
    static SoftwareBreakpoint& getInstance();
    
    // 添加断点
    bool addBreakpoint(uint64_t address, const BreakpointCallback& callback, 
                      const std::string& description = "");
    
    // 启用断点
    bool enableBreakpoint(uint64_t address);
    
    // 禁用断点
    bool disableBreakpoint(uint64_t address);
    
    // 移除断点
    bool removeBreakpoint(uint64_t address);
    
    // 启用所有断点
    void enableAll();
    
    // 禁用所有断点
    void disableAll();
    
    // 安装信号处理器
    bool installSignalHandler();
    
    // 安装线程断点检查
    void installThreadBreakpointChecker();
    
private:
    SoftwareBreakpoint();
    ~SoftwareBreakpoint();
    
    // 保存原始指令
    bool saveOriginalInstruction(uint64_t address, uint32_t& original_insn);
    
    // 写入断点指令
    bool writeBreakpointInstruction(uint64_t address);
    
    // 恢复原始指令
    bool restoreOriginalInstruction(uint64_t address);
    
    // 信号处理函数
    static void signalHandler(int sig, siginfo_t* info, void* context);
    
    // 断点处理函数
    void handleBreakpoint(uint64_t address, void* context);
    
    // 检查是否为断点地址
    Breakpoint* findBreakpoint(uint64_t address);
    
    std::vector<Breakpoint> breakpoints_;
    bool signal_handler_installed_;
    pthread_t checker_thread_;
    std::atomic<bool> running_;
};

#endif // HOOK_H