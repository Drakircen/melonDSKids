#include "ThreadSafePerformanceHintSession.h"

ThreadSafePerformanceHintSession::ThreadSafePerformanceHintSession(std::unique_ptr<PerformanceHintManager> manager) : manager(std::move(manager))
{
}

void ThreadSafePerformanceHintSession::createSession(const std::vector<int32_t>& threadIds, int64_t targetDurationNs)
{
    std::lock_guard<std::mutex> lock(sessionMutex);
    this->targetDurationNs = targetDurationNs;
    manager->createSession(threadIds, targetDurationNs);
    sessionActive = true;
}

void ThreadSafePerformanceHintSession::updateThreads(const std::vector<int32_t>& threadIds)
{
    std::lock_guard<std::mutex> lock(sessionMutex);
    if (!sessionActive)
        return;

    // The threads of a session can only be changed since Android 14
    manager->destroySession();
    manager->createSession(threadIds, targetDurationNs);
}

void ThreadSafePerformanceHintSession::reportActualWorkDuration(int64_t actualDurationNs)
{
    std::lock_guard<std::mutex> lock(sessionMutex);
    if (!sessionActive)
        return;

    manager->reportActualWorkDuration(actualDurationNs);
}

void ThreadSafePerformanceHintSession::updateTargetWorkDuration(int64_t targetDurationNs)
{
    std::lock_guard<std::mutex> lock(sessionMutex);
    if (!sessionActive)
        return;

    this->targetDurationNs = targetDurationNs;
    manager->updateTargetWorkDuration(targetDurationNs);
}

void ThreadSafePerformanceHintSession::destroySession()
{
    std::lock_guard<std::mutex> lock(sessionMutex);
    manager->destroySession();
    sessionActive = false;
}
