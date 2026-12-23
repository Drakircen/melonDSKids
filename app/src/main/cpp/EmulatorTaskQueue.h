#ifndef EMULATORTASKQUEUE_H
#define EMULATORTASKQUEUE_H

#include <algorithm>
#include <chrono>
#include <condition_variable>
#include <deque>
#include <functional>
#include <memory>
#include <mutex>
#include <utility>

/**
 * Runs tasks on the emulation thread in between frames, so that they can safely access the emulated console.
 */
class EmulatorTaskQueue
{
public:
    /**
     * @param wakeUp Called when a new task is waiting, in case the emulation thread is asleep
     */
    explicit EmulatorTaskQueue(std::function<void()> wakeUp) : wakeUp(std::move(wakeUp)) {}

    /**
     * Must be called before the emulation thread starts.
     */
    void open()
    {
        std::lock_guard<std::mutex> lock(mutex);
        isOpen = true;
    }

    /**
     * Must be called by the emulation thread before it ends. The tasks that are still waiting won't run.
     */
    void close()
    {
        std::lock_guard<std::mutex> lock(mutex);
        isOpen = false;
        for (auto& task : waitingTasks)
            task->isDone = true;
        waitingTasks.clear();
        taskDone.notify_all();
    }

    /**
     * Runs the task on the emulation thread and waits for it to finish. Must not be called from the emulation thread.
     *
     * @param timeout How long the task can wait for its turn. A task that has started is always waited for
     * @return The result of the task, or false if it didn't run
     */
    bool run(std::function<bool()> function, std::chrono::milliseconds timeout)
    {
        auto task = std::make_shared<Task>();
        task->function = std::move(function);
        {
            std::lock_guard<std::mutex> lock(mutex);
            if (!isOpen)
                return false;
            waitingTasks.push_back(task);
        }
        wakeUp();

        std::unique_lock<std::mutex> lock(mutex);
        if (!taskDone.wait_for(lock, timeout, [&] { return task->isStarted || task->isDone; }))
        {
            waitingTasks.erase(std::remove(waitingTasks.begin(), waitingTasks.end(), task), waitingTasks.end());
            return false;
        }

        taskDone.wait(lock, [&] { return task->isDone; });
        return task->result;
    }

    bool hasTasks()
    {
        std::lock_guard<std::mutex> lock(mutex);
        return !waitingTasks.empty();
    }

    /**
     * Must only be called by the emulation thread.
     */
    void runTasks()
    {
        std::unique_lock<std::mutex> lock(mutex);
        while (!waitingTasks.empty())
        {
            auto task = waitingTasks.front();
            waitingTasks.pop_front();
            task->isStarted = true;
            taskDone.notify_all();

            lock.unlock();
            bool result = task->function();
            lock.lock();

            task->result = result;
            task->isDone = true;
            taskDone.notify_all();
        }
    }

private:
    struct Task
    {
        std::function<bool()> function;
        bool isStarted = false;
        bool isDone = false;
        bool result = false;
    };

    std::function<void()> wakeUp;
    std::mutex mutex;
    std::condition_variable taskDone;
    std::deque<std::shared_ptr<Task>> waitingTasks;
    bool isOpen = false;
};

#endif //EMULATORTASKQUEUE_H
