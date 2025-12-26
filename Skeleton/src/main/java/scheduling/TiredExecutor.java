package scheduling;

import java.util.concurrent.PriorityBlockingQueue;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class TiredExecutor {

    private final TiredThread[] workers;
    private final PriorityBlockingQueue<TiredThread> idleMinHeap = new PriorityBlockingQueue<>();
    private final AtomicInteger inFlight = new AtomicInteger(0);

    public TiredExecutor(int numThreads) {
        // TODO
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
            inFlight.incrementAndGet();
            // sends a lambda that runs the task and when finished decrements inFlight and
            // adds the worker back to idle heap
            worker.newTask(() -> {
                try {
                    task.run();
                } finally {
                    // if this was the last task, wake up submitAll
                    if (inFlight.decrementAndGet() == 0) {
                        synchronized (this) { // synchronize on the same object submitAll synchronizes on
                            this.notifyAll();
                        }
                    }
                    idleMinHeap.add(worker); // return worker to idle
                }
            });

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Task submission interrupted: " + e.getMessage());
        }

    }

    public void submitAll(Iterable<Runnable> tasks) {
        // TODO: submit tasks one by one and wait until all finish
        for (Runnable task : tasks) {
            submit(task);
        }
        // wait until all tasks are finished
        synchronized (this) { // synchronize on this to be able to wait and be notified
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
        // wait for all workers to finish their tasks - כדי לוודא שלא יהיה מישהו שייגש
        // למטריצות או לווקטורים לפני שבאמת נגמרו כל החישובים
        for (int i = 0; i < workers.length; i++) {
            workers[i].join();
        }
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
}
