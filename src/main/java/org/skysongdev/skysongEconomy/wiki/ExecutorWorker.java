package org.skysongdev.skysongEconomy.wiki;

import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/** A {@link Worker} on one daemon thread, so publishes never overlap and never hold up shutdown. */
public final class ExecutorWorker implements Worker {
    private final ScheduledExecutorService executor;
    private final Logger logger;

    /** @param threadName the thread's name, shown in thread dumps */
    public ExecutorWorker(String threadName, Logger logger) {
        this.logger = logger;
        this.executor = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, threadName);
            thread.setDaemon(true);
            return thread;
        });
    }

    @Override
    public Pending later(Duration delay, Runnable task) {
        try {
            ScheduledFuture<?> future = executor.schedule(guarded(task), delay.toMillis(), TimeUnit.MILLISECONDS);
            return () -> future.cancel(false);
        } catch (RejectedExecutionException e) {
            // Closed: the plugin is shutting down.
            return () -> { };
        }
    }

    @Override
    public void now(Runnable task) {
        try {
            executor.execute(guarded(task));
        } catch (RejectedExecutionException e) {
            // Closed: the plugin is shutting down.
        }
    }

    @Override
    public void close(Duration wait) {
        executor.shutdownNow();
        try {
            if (!executor.awaitTermination(wait.toMillis(), TimeUnit.MILLISECONDS)) {
                logger.warning("The wiki price publish still running was left to stop on its own");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** A task that fails is logged, and the thread carries on with the next. */
    private Runnable guarded(Runnable task) {
        return () -> {
            try {
                task.run();
            } catch (RuntimeException e) {
                logger.log(Level.WARNING, "Publishing wiki prices failed unexpectedly", e);
            }
        };
    }
}
