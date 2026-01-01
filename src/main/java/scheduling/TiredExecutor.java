package scheduling;

import java.util.concurrent.PriorityBlockingQueue;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class TiredExecutor {

    private final TiredThread[] workers;
    private final PriorityBlockingQueue<TiredThread> idleMinHeap = new PriorityBlockingQueue<>();
    private final AtomicInteger inFlight = new AtomicInteger(0);

    public TiredExecutor(int numThreads) {
        // TODO
        if (numThreads < 1) {
            throw new IllegalArgumentException("numThreads must be at least 1");
        }
        workers = new TiredThread[numThreads];
        for (int i = 0; i < numThreads; i++) {
            double fatigueFactor = 0.5 + Math.random(); // creates fatigue factor between 0.5 and 1.5
            workers[i] = new TiredThread(i, fatigueFactor);
            workers[i].start(); // start the worker thread, will wait for tasks
            idleMinHeap.add(workers[i]); // add all workers to the idle min-heap
        }
    }

    public void submit(Runnable task) {
        // TODO
        if (task == null) {
            throw new IllegalArgumentException("task cannot be null");
        }
        try {
            TiredThread worker = idleMinHeap.take(); // take least tired idle worker
            try {
                // wrap the task to notify executor when done
                Runnable wrappedTask = () -> {
                    try {
                        task.run();
                    } finally {
                        // Notify executor that worker is idle after task completes
                        workerBecameIdle(worker);
                    }
                };
                // assign task to worker
                worker.newTask(wrappedTask);
                inFlight.incrementAndGet(); // only increment if task was successfully assigned
            } catch (IllegalStateException e) {
                // If task assignment failed, put worker back in heap
                idleMinHeap.add(worker);
                throw e; //throw exception , for debugging purposes
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            // If interrupted while waiting for a worker, the task is lost
            // This is an exceptional case - normally workers should be available
            System.err.println("Task submission interrupted: " + e.getMessage());
        }
    }

    public void submitAll(Collection<Runnable> tasks) {
        //submit all tasks in the collection
        for (Runnable task : tasks) {
            submit(task);
        }
        // wait for all tasks to finish
        synchronized (this) {
            while (inFlight.get() > 0) {
                try {
                    this.wait(); // go to sleep until notified that all tasks is finished
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    System.err.println("Waiting for tasks interrupted: " + e.getMessage());
                }
            }
        }
    }

    public void shutdown() throws InterruptedException {
        // TODO
        for (int i = 0; i < workers.length; i++) {
            workers[i].shutdown();
        }
        System.out.println(
                "[TiredE] Waiting for all workers to finish their tasks. Current system time: " + System.nanoTime());
        // wait for all workers to finish their tasks and shutdown properly
        for (int i = 0; i < workers.length; i++) {
            workers[i].join(); // wait for worker to finish
        }
        System.out.println("[TiredE] All workers have finished their tasks. Current system time: " + System.nanoTime());
    }

    public synchronized String getWorkerReport() {
        // TODO: return readable statistics for each worker
        String report = "";
        for (int i = 0; i < workers.length; i++) {
            TiredThread worker = workers[i];
            report = report + "Worker ID: " + worker.getWorkerId() + ", Fatigue: " + worker.getFatigue()
                    + ", Total time worked: " + worker.getTimeUsed() + ", Total time rested: " + worker.getTimeIdle()
                    + "\n";
        }
        return report;

    }

    // Helper function called by the lambda when the worker becomes idle
    public void workerBecameIdle(TiredThread w) {
        idleMinHeap.add(w);
        if (inFlight.decrementAndGet() == 0) {
            synchronized (this) {
                notifyAll();
            }
        }
    }

    // function to get the workers for testing purposes only
    public TiredThread[] getWorkers() {
        return workers.clone(); // return a copy to prevent external modification
    }
}
