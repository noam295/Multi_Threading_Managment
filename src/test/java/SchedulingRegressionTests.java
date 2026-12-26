import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import parser.ComputationNode;
import scheduling.TiredExecutor;
import scheduling.TiredThread;
import spl.lae.LinearAlgebraEngine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(10)
public class SchedulingRegressionTests {
    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new AssertionError("Timed out waiting for task coordination");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    private static Thread start(FutureTask<Void> task) {
        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    private static void awaitWaiting(Thread thread) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (thread.getState() != Thread.State.WAITING && thread.isAlive()
                && System.nanoTime() < deadline) {
            Thread.sleep(1);
        }
        assertEquals(Thread.State.WAITING, thread.getState());
    }

    private static void awaitStatistics(TiredThread worker) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while ((worker.isBusy() || worker.getTimeUsed() == 0) && System.nanoTime() < deadline) {
            Thread.sleep(1);
        }
        assertFalse(worker.isBusy());
        assertTrue(worker.getTimeUsed() > 0);
    }

    @Test
    void statisticsAreFinalBeforeWorkerIsPublished() throws Exception {
        AtomicBoolean busyAtCompletion = new AtomicBoolean(true);
        AtomicLong usedAtCompletion = new AtomicLong();
        AtomicLong idleAtCompletion = new AtomicLong();
        TiredExecutor executor = new TiredExecutor(1) {
            @Override
            public void workerBecameIdle(TiredThread worker) {
                busyAtCompletion.set(worker.isBusy());
                usedAtCompletion.set(worker.getTimeUsed());
                idleAtCompletion.set(worker.getTimeIdle());
                super.workerBecameIdle(worker);
            }
        };
        try {
            executor.submitAll(List.of(() -> {}));
            assertFalse(busyAtCompletion.get(), "An available worker must no longer be busy");
            assertTrue(usedAtCompletion.get() > 0, "Completion must include this task's work time");
            assertTrue(idleAtCompletion.get() > 0);
            assertEquals(usedAtCompletion.get(), executor.getWorkers()[0].getTimeUsed());
        } finally {
            executor.shutdown();
        }
    }

    @Test
    void completedWorkerIsReinsertedWithCurrentFatigue() throws Exception {
        AtomicReference<TiredThread> slowWorker = new AtomicReference<>();
        AtomicReference<TiredThread> fastWorker = new AtomicReference<>();
        CountDownLatch slowCompleted = new CountDownLatch(1);
        CountDownLatch publishSlow = new CountDownLatch(1);
        CountDownLatch slowPublished = new CountDownLatch(1);
        CountDownLatch returnSlow = new CountDownLatch(1);
        CountDownLatch fastPublished = new CountDownLatch(1);
        TiredExecutor executor = new TiredExecutor(2) {
            @Override
            public void workerBecameIdle(TiredThread worker) {
                if (worker == slowWorker.get()) {
                    slowCompleted.countDown();
                    await(publishSlow);
                }
                super.workerBecameIdle(worker);
                if (worker == slowWorker.get()) {
                    slowPublished.countDown();
                    await(returnSlow);
                } else {
                    fastPublished.countDown();
                }
            }
        };
        try {
            executor.submit(() -> {
                slowWorker.set((TiredThread) Thread.currentThread());
                try {
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            await(slowCompleted);
            // The other worker finishes and is already in the heap when the slow one returns.
            executor.submit(() -> fastWorker.set((TiredThread) Thread.currentThread()));
            await(fastPublished);
            awaitStatistics(fastWorker.get());
            publishSlow.countDown();
            await(slowPublished);
            returnSlow.countDown();
            awaitStatistics(slowWorker.get());
            assertTrue(slowWorker.get().getFatigue() > fastWorker.get().getFatigue());
            AtomicReference<TiredThread> selected = new AtomicReference<>();
            executor.submitAll(List.of(() -> selected.set((TiredThread) Thread.currentThread())));
            assertSame(fastWorker.get(), selected.get(), "Choose the current minimum fatigue");
        } finally {
            publishSlow.countDown();
            returnSlow.countDown();
            executor.shutdown();
        }
    }

    @Test
    void workersRunInParallelAndSubmissionsAndBatchesWait() throws Exception {
        TiredExecutor executor = new TiredExecutor(3);
        CountDownLatch entered = new CountDownLatch(3);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger completed = new AtomicInteger();
        Runnable task = () -> {
            entered.countDown();
            await(release);
            completed.incrementAndGet();
        };
        FutureTask<Void> batch = new FutureTask<>(() -> executor.submitAll(Collections.nCopies(3, task)), null);
        start(batch);
        try {
            await(entered); // All three workers must enter before any is allowed to finish.
            assertThrows(TimeoutException.class, () -> batch.get(30, TimeUnit.MILLISECONDS));
            FutureTask<Void> extra = new FutureTask<>(() -> executor.submit(completed::incrementAndGet), null);
            Thread submitter = start(extra);
            awaitWaiting(submitter);
            assertThrows(TimeoutException.class, () -> extra.get(30, TimeUnit.MILLISECONDS));
            release.countDown();
            batch.get(5, TimeUnit.SECONDS);
            extra.get(5, TimeUnit.SECONDS);
            executor.submitAll(List.of());
            assertEquals(4, completed.get());
        } finally {
            release.countDown();
            executor.shutdown();
        }
        for (TiredThread worker : executor.getWorkers()) {
            assertFalse(worker.isAlive());
            assertFalse(worker.isBusy());
        }
    }

    @Test
    void fastBatchesAndTaskFailuresKeepCompletionAccountingCorrect() throws Exception {
        TiredExecutor executor = new TiredExecutor(4);
        AtomicInteger completed = new AtomicInteger();
        CountDownLatch startSubmissions = new CountDownLatch(1);
        try {
            List<FutureTask<Void>> producers = new ArrayList<>();
            for (int producer = 0; producer < 4; producer++) {
                AtomicInteger producerCompleted = new AtomicInteger();
                FutureTask<Void> submissions = new FutureTask<>(() -> {
                    await(startSubmissions);
                    for (int batch = 1; batch <= 5; batch++) {
                        executor.submitAll(Collections.nCopies(250, () -> {
                            completed.incrementAndGet();
                            producerCompleted.incrementAndGet();
                        }));
                        assertEquals(batch * 250, producerCompleted.get());
                    }
                }, null);
                producers.add(submissions);
                start(submissions);
            }
            startSubmissions.countDown();
            for (FutureTask<Void> producer : producers) {
                producer.get(5, TimeUnit.SECONDS);
            }
            assertEquals(5000, completed.get());
            for (TiredThread worker : executor.getWorkers()) {
                assertFalse(worker.isBusy());
                assertTrue(worker.getTimeUsed() > 0);
            }
            executor.submitAll(List.of(() -> { throw new IllegalStateException("expected test failure"); }));
            executor.submitAll(List.of(completed::incrementAndGet));
            assertEquals(5001, completed.get());
        } finally {
            startSubmissions.countDown();
            executor.shutdown();
        }
    }

    @Test
    void interruptedSubmissionRejectsWorkAndPreservesInterrupt() throws Exception {
        TiredExecutor executor = new TiredExecutor(1);
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicBoolean interrupted = new AtomicBoolean();
        AtomicBoolean ran = new AtomicBoolean();
        executor.submit(() -> {
            entered.countDown();
            await(release);
        });
        FutureTask<Void> submission = new FutureTask<>(() -> {
            try {
                executor.submit(() -> ran.set(true));
            } finally {
                interrupted.set(Thread.currentThread().isInterrupted());
            }
        }, null);
        Thread submitter = start(submission);
        try {
            await(entered);
            awaitWaiting(submitter);
            submitter.interrupt();
            ExecutionException failure = assertThrows(ExecutionException.class,
                    () -> submission.get(5, TimeUnit.SECONDS));
            assertInstanceOf(IllegalStateException.class, failure.getCause());
            assertTrue(interrupted.get());
        } finally {
            release.countDown();
            executor.shutdown();
        }
        assertFalse(ran.get());
    }

    @Test
    void interruptedBatchWaitFailsPromptlyAndPreservesInterrupt() throws Exception {
        TiredExecutor executor = new TiredExecutor(1);
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicBoolean interrupted = new AtomicBoolean();
        FutureTask<Void> batch = new FutureTask<>(() -> {
            try {
                executor.submitAll(List.of(() -> {
                    entered.countDown();
                    await(release);
                }));
            } finally {
                interrupted.set(Thread.currentThread().isInterrupted());
            }
        }, null);
        Thread submitter = start(batch);
        try {
            await(entered);
            awaitWaiting(submitter);
            submitter.interrupt();
            ExecutionException failure = assertThrows(ExecutionException.class,
                    () -> batch.get(5, TimeUnit.SECONDS));
            assertInstanceOf(IllegalStateException.class, failure.getCause());
            assertTrue(interrupted.get());
        } finally {
            release.countDown();
            executor.shutdown();
        }
    }

    @Test
    void shutdownWakesBlockedSubmittersAndWaitsForAcceptedWork() throws Exception {
        TiredExecutor executor = new TiredExecutor(1);
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        executor.submit(() -> {
            entered.countDown();
            await(release);
        });
        await(entered);
        FutureTask<Void> submission = new FutureTask<>(() -> executor.submit(() -> {}), null);
        Thread submitter = start(submission);
        FutureTask<Void> shutdown = new FutureTask<>(() -> {
            executor.shutdown();
            return null;
        });
        try {
            awaitWaiting(submitter);
            start(shutdown);
            ExecutionException failure = assertThrows(ExecutionException.class,
                    () -> submission.get(5, TimeUnit.SECONDS));
            assertInstanceOf(IllegalStateException.class, failure.getCause());
            assertThrows(TimeoutException.class, () -> shutdown.get(30, TimeUnit.MILLISECONDS));
            release.countDown();
            shutdown.get(5, TimeUnit.SECONDS);
            assertThrows(IllegalStateException.class, () -> executor.submit(() -> {}));
            executor.shutdown(); // Idempotent and does not leave poison pills blocking a queue.
            assertFalse(executor.getWorkers()[0].isAlive());
        } finally {
            release.countDown();
            executor.shutdown();
        }
    }

    @Test
    void workerDrainsQueuedWorkAndDeliversShutdownDespiteInterruption() throws Exception {
        double factor = 1.25;
        TiredThread worker = new TiredThread(0, factor);
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger completed = new AtomicInteger();
        AtomicBoolean interrupted = new AtomicBoolean();
        worker.start();
        worker.newTask(() -> {
            entered.countDown();
            await(release);
            completed.incrementAndGet();
        });
        await(entered);
        worker.newTask(completed::incrementAndGet);
        FutureTask<Void> shutdown = new FutureTask<>(() -> {
            Thread.currentThread().interrupt();
            worker.shutdown();
            interrupted.set(Thread.currentThread().isInterrupted());
            return null;
        });
        Thread stopper = start(shutdown);
        try {
            awaitWaiting(stopper);
            release.countDown();
            shutdown.get(5, TimeUnit.SECONDS);
            worker.join(5000);
            assertFalse(worker.isAlive());
            assertEquals(2, completed.get());
            assertTrue(interrupted.get());
            assertTrue(worker.getTimeIdle() > 0);
            assertTrue(worker.getTimeUsed() > 0);
            assertEquals(factor * worker.getTimeUsed(), worker.getFatigue());
            assertThrows(IllegalStateException.class, () -> worker.newTask(() -> {}));
            worker.shutdown();
        } finally {
            release.countDown();
            worker.shutdown();
            worker.join(5000);
        }
    }

    @Test
    void nestedMatrixResultsMatchSerialArithmeticWithOneAndFourWorkers() {
        for (int threads : new int[]{1, 4}) {
            double[][] a = new double[24][12];
            double[][] b = new double[12][16];
            double[][] c = new double[24][16];
            double[][] expected = new double[16][24];
            for (int i = 0; i < a.length; i++) {
                for (int k = 0; k < b.length; k++) {
                    a[i][k] = i - k;
                    for (int j = 0; j < b[k].length; j++) {
                        b[k][j] = k + j;
                    }
                }
                for (int j = 0; j < c[i].length; j++) {
                    c[i][j] = i + j;
                    expected[j][i] = -c[i][j];
                    for (int k = 0; k < b.length; k++) {
                        expected[j][i] -= a[i][k] * b[k][j];
                    }
                }
            }
            ComputationNode product = new ComputationNode("*", List.of(new ComputationNode(a), new ComputationNode(b)));
            ComputationNode sum = new ComputationNode("+", List.of(product, new ComputationNode(c)));
            ComputationNode transpose = new ComputationNode("T", List.of(sum));
            ComputationNode root = new ComputationNode("-", List.of(transpose));
            ComputationNode result = new LinearAlgebraEngine(threads).run(root);
            assertNotNull(result);
            double[][] actual = result.getMatrix();
            assertEquals(expected.length, actual.length);
            for (int row = 0; row < expected.length; row++) {
                assertArrayEquals(expected[row], actual[row], "threads=" + threads + ", row=" + row);
            }
        }
    }
}
