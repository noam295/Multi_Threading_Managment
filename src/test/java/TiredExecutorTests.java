import org.junit.jupiter.api.Test;
import scheduling.TiredExecutor;
import scheduling.TiredThread;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TiredExecutorTests {

    // test submitAll waits for all tasks to finish
    @Test
    public void testSubmitAllWait() throws InterruptedException {
        int numTasks = 10;
        TiredExecutor executor = new TiredExecutor(4); // you can change the number of threads
        AtomicInteger counter = new AtomicInteger(0);
        List<Runnable> tasks = new ArrayList<>();

        for (int i = 0; i < numTasks; i++) {
            tasks.add(() -> {
                try {
                    Thread.sleep(5);
                } catch (Exception e) {
                }
                counter.incrementAndGet();
            });
        }

        executor.submitAll(tasks); // This should block until all tasks are done

        if (counter.get() != numTasks) {
            try {
                executor.shutdown();
            } catch (Exception e) {
            }
            throw new RuntimeException(
                    "Sync Error: submitAll returned before all tasks finished. Count: " + counter.get());
        }

        try {
            executor.shutdown();
        } catch (Exception e) {
        }
    }

    // test number of threads less than 1
    @Test
    public void testInvalidThreadCount() {

        assertThrows(IllegalArgumentException.class, () -> new TiredExecutor(0));
    }

    // test submitting null task
    @Test
    public void testSubmitNullTask() {
        TiredExecutor executor = new TiredExecutor(1);
        try {
            // The specific line that causes the error is wrapped here
            assertThrows(IllegalArgumentException.class, () -> executor.submit(null));
        } finally {
            try {
                executor.shutdown();
            } catch (Exception e) {
            }
        }
    }

    // test fatigue fairness
    @Test
    public void testFatigueFairness() throws InterruptedException {
        int numThreads = 50; //you can change the number of threads (3, 5, 10, etc.)
        TiredExecutor executor = new TiredExecutor(numThreads);
        List<Runnable> tasks = new ArrayList<>();

        // generate 100 tasks
        for (int i = 0; i < 100; i++) {
            tasks.add(() -> {
                try {
                    // Sleep is implied to be approximate, logic relies on CPU scheduling
                    Thread.sleep(5);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }
        // submit all tasks
        executor.submitAll(tasks);

        executor.shutdown();
        // getting worker threads using helper method
        TiredThread[] workers = executor.getWorkers();
        // calculating min and max fatigue and active workers
        double minFatigue = Double.MAX_VALUE;
        double maxFatigue = Double.MIN_VALUE;

        int activeWorkers = 0;
        // analyzing each worker's fatigue and time used
        for (TiredThread worker : workers) {
            double fatigue = worker.getFatigue();
            long timeUsed = worker.getTimeUsed();

            System.out.println("Worker " + worker.getWorkerId() +
                    " | Time: " + timeUsed + "ns | Fatigue: " + fatigue);

            if (timeUsed > 0) {
                activeWorkers++;
            }
            // updating min and max fatigue if needed
            if (fatigue < minFatigue)
                minFatigue = fatigue;
            if (fatigue > maxFatigue)
                maxFatigue = fatigue;
        }
        // checks for starvation - we accpect all threads should have worked (50 tasks
        // on 3 threads)
        if (activeWorkers != numThreads) {
            throw new RuntimeException("Starvation detected! Only " + activeWorkers +
                    " out of " + numThreads + " threads worked.");
        }

        // calculating fatigue difference
        double diff = maxFatigue - minFatigue;

        // setting threshold for acceptable fatigue variance (20ms equivalent in nanoseconds)
        double threshold = 20_000_000.0; // 20ms equivalent fatigue variance

        System.out.println("Max Fatigue Diff: " + diff);
        // checking if difference exceeds threshold
        if (diff > threshold) {
            throw new RuntimeException("Fairness logic failed! Diff (" + diff +
                    ") exceeded threshold (" + threshold + ")");
        }
    }

}