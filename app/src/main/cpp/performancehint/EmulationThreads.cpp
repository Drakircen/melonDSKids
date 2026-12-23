#include "EmulationThreads.h"

#include <algorithm>
#include <fstream>
#include <sched.h>
#include <string>
#include <unistd.h>
#include <utility>
#include "Platform.h"

using namespace melonDS;

std::mutex EmulationThreads::mutex;
std::vector<int32_t> EmulationThreads::threadIds;
std::atomic_uint32_t EmulationThreads::version = 0;
std::atomic_bool EmulationThreads::useFastCoresOnly = false;

static thread_local bool isCurrentThreadEmulation = false;

// The emulation thread and the renderer need one core each
static const int MIN_FAST_CORES = 2;

static void runOnFastCores()
{
    // Pairs of maximum frequency and core
    std::vector<std::pair<long, int>> cores;
    long coreCount = sysconf(_SC_NPROCESSORS_CONF);
    for (int core = 0; core < coreCount && core < CPU_SETSIZE; core++)
    {
        std::ifstream file("/sys/devices/system/cpu/cpu" + std::to_string(core) + "/cpufreq/cpuinfo_max_freq");
        long frequency = 0;
        if (file >> frequency)
            cores.emplace_back(frequency, core);
    }
    if (cores.size() < MIN_FAST_CORES)
        return;

    std::sort(cores.rbegin(), cores.rend());
    long minFrequency = cores[MIN_FAST_CORES - 1].first;
    cpu_set_t set;
    CPU_ZERO(&set);
    for (auto [frequency, core] : cores)
    {
        if (frequency >= minFrequency)
            CPU_SET(core, &set);
    }

    if (sched_setaffinity(0, sizeof(set), &set) != 0)
        Platform::Log(Platform::LogLevel::Warn, "Failed to choose the fast cores\n");
}

void EmulationThreads::onEmulationStarted(bool fastCoresOnly)
{
    isCurrentThreadEmulation = true;
    useFastCoresOnly = fastCoresOnly;
    add();
}

void EmulationThreads::onEmulationStopped()
{
    isCurrentThreadEmulation = false;
    remove();
}

bool EmulationThreads::isEmulationThread()
{
    return isCurrentThreadEmulation;
}

void EmulationThreads::onWorkerStarted()
{
    add();
}

void EmulationThreads::onWorkerStopped()
{
    remove();
}

std::vector<int32_t> EmulationThreads::getThreadIds()
{
    std::lock_guard<std::mutex> lock(mutex);
    return threadIds;
}

void EmulationThreads::add()
{
    if (useFastCoresOnly)
        runOnFastCores();

    std::lock_guard<std::mutex> lock(mutex);
    threadIds.push_back(gettid());
    version++;
}

void EmulationThreads::remove()
{
    std::lock_guard<std::mutex> lock(mutex);
    threadIds.erase(std::remove(threadIds.begin(), threadIds.end(), gettid()), threadIds.end());
    version++;
}
