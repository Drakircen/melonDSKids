#ifndef MELONDS_ANDROID_EMULATIONTHREADS_H
#define MELONDS_ANDROID_EMULATIONTHREADS_H

#include <atomic>
#include <cstdint>
#include <mutex>
#include <vector>

/**
 * Keeps track of the threads that have to finish their work in time for each frame: the emulation thread, and the ones that it creates to share its work with, such as the
 * one of the software renderer.
 */
class EmulationThreads
{
public:
    /**
     * Must be called when the emulation thread starts and ends.
     *
     * @param useFastCoresOnly Whether to keep these threads on the fastest cores, instead of letting the system choose
     */
    static void onEmulationStarted(bool useFastCoresOnly);
    static void onEmulationStopped();

    static bool isEmulationThread();

    /**
     * Must be called by the threads that are created by the emulation thread.
     */
    static void onWorkerStarted();
    static void onWorkerStopped();

    static std::vector<int32_t> getThreadIds();

    /**
     * Changes each time a thread is added or removed.
     */
    static uint32_t getVersion() { return version.load(std::memory_order_relaxed); }

private:
    static void add();
    static void remove();

    static std::mutex mutex;
    static std::vector<int32_t> threadIds;
    static std::atomic_uint32_t version;
    static std::atomic_bool useFastCoresOnly;
};

#endif
