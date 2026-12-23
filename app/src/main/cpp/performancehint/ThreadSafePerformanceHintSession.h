#ifndef MELONDS_ANDROID_THREADSAFEPERFORMANCEHINTSESSION_H
#define MELONDS_ANDROID_THREADSAFEPERFORMANCEHINTSESSION_H

#include <memory>
#include <mutex>
#include "PerformanceHintManager.h"

class ThreadSafePerformanceHintSession
{
public:
    explicit ThreadSafePerformanceHintSession(std::unique_ptr<PerformanceHintManager> manager);
    void createSession(const std::vector<int32_t>& threadIds, int64_t targetDurationNs);
    void updateThreads(const std::vector<int32_t>& threadIds);
    void reportActualWorkDuration(int64_t actualDurationNs);
    void updateTargetWorkDuration(int64_t targetDurationNs);
    void destroySession();

private:
    std::unique_ptr<PerformanceHintManager> manager;
    std::mutex sessionMutex;
    bool sessionActive = false;
    int64_t targetDurationNs = 0;
};

#endif
