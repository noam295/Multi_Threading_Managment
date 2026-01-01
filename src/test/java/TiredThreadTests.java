import org.junit.jupiter.api.Test;
import scheduling.TiredThread;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.concurrent.atomic.AtomicBoolean;

public class TiredThreadTests {
    // test that a task is executed
    @Test
    public void testTaskExecution() throws InterruptedException {
        TiredThread worker = new TiredThread(1, 1.0);
        worker.start();

        AtomicBoolean ran = new AtomicBoolean(false);
        worker.newTask(() -> ran.set(true));

        Thread.sleep(100);

        worker.shutdown();
        worker.join(); // wait for thread to finish

        if (!ran.get()) {
            throw new RuntimeException("Thread Error: Task was not executed.");
        }
    }

    // test fatigue calculation
    @Test
    public void testFatigueCalculation() throws InterruptedException {
        double fatigueFactor = 2.0;
        TiredThread worker = new TiredThread(1, fatigueFactor);
        worker.start();

        worker.newTask(() -> {
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
            }
        });

        Thread.sleep(200); // wait for task to finish
        worker.shutdown();

        if (worker.getTimeUsed() == 0) {
            throw new RuntimeException("Metrics Error: timeUsed should be greater than 0.");
        }

        // בדיקה שהפילטור (Fatigue Factor) עובד: Fatigue = TimeUsed * Factor
        double expectedFatigue = worker.getTimeUsed() * fatigueFactor;
        if (Math.abs(worker.getFatigue() - expectedFatigue) > 0.001) {
            throw new RuntimeException("Metrics Error: Fatigue calculation is wrong.");
        }
    }

    // test queue overflow: one task should fail when queue is full
    @Test
    public void testQueueOverflow() throws InterruptedException {
        TiredThread worker = new TiredThread(1, 1.0);
        worker.start();

        // task 1 - long running will occupy the thread
        worker.newTask(() -> {
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
            }
        });

        Thread.sleep(50); // give some time to ensure the first task is running

        // task 2: enters the queue (Queue size 1)
        worker.newTask(() -> {
        });

        // task 3: should fail because thread is busy and queue is full
        try {
            assertThrows(IllegalStateException.class, () -> worker.newTask(() -> {
            }));
        } finally {
            worker.shutdown(); // ensure shutdown even if failed
        }
    }
}
