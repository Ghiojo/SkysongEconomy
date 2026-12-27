package org.skysongdev.skysongEconomy.wiki;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ExecutorWorkerTest {
    private static Logger quietLogger() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.setLevel(Level.OFF);
        return logger;
    }

    @Test
    void carriesOnAfterATaskFails() throws InterruptedException {
        ExecutorWorker worker = new ExecutorWorker("test worker", quietLogger());
        CountDownLatch ran = new CountDownLatch(1);
        worker.now(() -> {
            throw new IllegalStateException("boom");
        });
        worker.now(ran::countDown);
        assertTrue(ran.await(5, TimeUnit.SECONDS));
        worker.close(Duration.ofSeconds(1));
    }

    @Test
    void closingInterruptsARunningTaskAndStopsQuickly() throws InterruptedException {
        ExecutorWorker worker = new ExecutorWorker("test worker", quietLogger());
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch interrupted = new CountDownLatch(1);
        worker.now(() -> {
            started.countDown();
            try {
                Thread.sleep(60_000);
            } catch (InterruptedException e) {
                interrupted.countDown();
            }
        });
        assertTrue(started.await(5, TimeUnit.SECONDS));
        long before = System.nanoTime();
        worker.close(Duration.ofSeconds(3));
        assertTrue(interrupted.await(1, TimeUnit.SECONDS));
        assertTrue(System.nanoTime() - before < TimeUnit.SECONDS.toNanos(3));

        // Closed: later tasks are dropped, not thrown.
        worker.now(() -> { });
        worker.later(Duration.ofSeconds(1), () -> { }).cancel();
    }
}
