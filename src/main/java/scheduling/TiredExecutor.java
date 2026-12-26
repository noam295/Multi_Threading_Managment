package scheduling;

import java.util.concurrent.PriorityBlockingQueue;
import java.util.Collection;
import java.util.concurrent.atomic.AtomicInteger;

public class TiredExecutor {

    private final TiredThread[] workers;
    private final PriorityBlockingQueue<TiredThread> idleMinHeap = new PriorityBlockingQueue<>();
    private final AtomicInteger inFlight = new AtomicInteger(0);
    private boolean shutdown; // Guarded by this executor

    public TiredExecutor(int numThreads) {
        if (numThreads < 1) {
            throw new IllegalArgumentException("numThreads must be at least 1");
        }
        workers = new TiredThread[numThreads];
        for (int i = 0; i < numThreads; i++) {
            double fatigueFactor = 0.5 + Math.random(); // creates fatigue factor between 0.5 and 1.5
            workers[i] = new TiredThread(i, fatigueFactor) {
                @Override
                void taskCompleted() {
                    workerBecameIdle(this);
                }
            };
            workers[i].start(); // start the worker thread, will wait for tasks
            idleMinHeap.add(workers[i]); // add all workers to the idle min-heap
        }
    }

    public void submit(Runnable task) {
        if (task == null) {
            throw new IllegalArgumentException("task cannot be null");
        }
        synchronized (this) {
            try {
                while (!shutdown && idleMinHeap.isEmpty()) {
                    wait();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Task submission interrupted", e);
            }
            if (shutdown) {
                throw new IllegalStateException("Executor has been shut down");
            }
            TiredThread worker = idleMinHeap.remove(); // Least fatigued idle worker
            // Register before publishing the task: even an immediate task can finish now.
            inFlight.incrementAndGet();
            try {
                worker.newTask(task);
            } catch (RuntimeException e) {
                inFlight.decrementAndGet();
                idleMinHeap.add(worker);
                notifyAll();
                throw e;
            }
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
                    throw new IllegalStateException("Waiting for tasks interrupted", e);
                }
            }
        }
    }

    public void shutdown() throws InterruptedException {
        synchronized (this) {
            shutdown = true;
            notifyAll(); // Wake submitters waiting for an idle worker so they can reject.
        }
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
        String report = "";
        for (int i = 0; i < workers.length; i++) {
            TiredThread worker = workers[i];
            report = report + "Worker ID: " + worker.getWorkerId() + ", Fatigue: " + worker.getFatigue()
                    + ", Total time worked: " + worker.getTimeUsed() + ", Total time rested: " + worker.getTimeIdle()
                    + "\n";
        }
        return report;

    }

    // Called only after the worker has updated its statistics and cleared busy.
    public synchronized void workerBecameIdle(TiredThread w) {
        // Fatigue stays unchanged while queued, so reinsertion restores heap order.
        idleMinHeap.add(w);
        inFlight.decrementAndGet();
        notifyAll(); // Both batch waiters and submitters may now make progress.
    }

    // function to get the workers for testing purposes only
    public TiredThread[] getWorkers() {
        return workers.clone(); // return a copy to prevent external modification
    }
}
