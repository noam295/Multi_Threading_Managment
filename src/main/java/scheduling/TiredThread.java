package scheduling;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public class TiredThread extends Thread implements Comparable<TiredThread> {

    private static final Runnable POISON_PILL = () -> {
    }; // Special task to signal shutdown

    private final int id; // Worker index assigned by the executor
    private final double fatigueFactor; // Multiplier for fatigue calculation

    private final AtomicBoolean alive = new AtomicBoolean(true); // Indicates if the worker should keep running

    // Single-slot handoff queue; executor will put tasks here
    private final BlockingQueue<Runnable> handoff = new ArrayBlockingQueue<>(1);

    private final AtomicBoolean busy = new AtomicBoolean(false); // Indicates if the worker is currently executing a
                                                                 // task

    private final AtomicLong timeUsed = new AtomicLong(0); // Total time spent executing tasks
    private final AtomicLong timeIdle = new AtomicLong(0); // Total time spent idle
    private final AtomicLong idleStartTime = new AtomicLong(0); // Timestamp when the worker became idle

    public TiredThread(int id, double fatigueFactor) {
        this.id = id;
        this.fatigueFactor = fatigueFactor;
        this.idleStartTime.set(System.nanoTime());
        setName(String.format("FF=%.2f", fatigueFactor));
    }

    public int getWorkerId() {
        return id;
    }

    public double getFatigue() {
        return fatigueFactor * timeUsed.get();
    }

    public boolean isBusy() {
        return busy.get();
    }

    public long getTimeUsed() {
        return timeUsed.get();
    }

    public long getTimeIdle() {
        return timeIdle.get();
    }

    /**
     * Assign a task to this worker.
     * This method is non-blocking: if the worker is not ready to accept a task,
     * it throws IllegalStateException.
     */
    public void newTask(Runnable task) {
        // TODO
        // try to put the task into the handoff queue without blocking, if the queue is full, throw exception
        if (!handoff.offer(task)) {
            throw new IllegalStateException("Worker " + this.id + " is not ready to accept a new task.");
        }
    }

    /**
     * Request this worker to stop after finishing current task.
     * Inserts a poison pill so the worker wakes up and exits.
     */
    public void shutdown() {
        // TODO
        // insert the poison pill into the handoff queue
        // if handoff is full, block until space is available
        try {
            this.handoff.put(POISON_PILL);
            this.alive.set(false); // set the alive flag to false

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Shutdown interrupted: " + e.getMessage());
        }
    }

     @Override
    public void run() {
        // TODO
        try { // catch InterruptedException from handoff.take()
            while (alive.get()) {

                Runnable task = handoff.take(); // block until a task is available
                // check for poison pill before executing to ensure we dont set busy to true unnecessarily
                if (task == POISON_PILL) {
                    break;
                }
                busy.set(true);// worker received a task, set busy to true
                // record idle time
                long startWorkTime = System.nanoTime();
                long idleDuration = startWorkTime - idleStartTime.get();
                timeIdle.addAndGet(idleDuration);
                // this try catch to ensure that even if the task throws an exception,
                // we still record the time used and keep running in the loop
                try {
                    task.run();
                } catch (Throwable t) {
                    System.err.println("Worker " + this.id + " encountered an error: " + t.getMessage());
                } finally { // always update the time statistics, and set busy to false
                    long endWorkTime = System.nanoTime();
                    long workDuration = endWorkTime - startWorkTime;
                    timeUsed.addAndGet(workDuration);
                    busy.set(false);
                    idleStartTime.set(System.nanoTime());
                }
            }

        }
        // in case of interruption, set the interrupt flag again
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
   
    @Override
    public int compareTo(TiredThread o) {
        // TODO
        return Double.compare(this.getFatigue(), o.getFatigue()); // compare based on fatigue
    }

}