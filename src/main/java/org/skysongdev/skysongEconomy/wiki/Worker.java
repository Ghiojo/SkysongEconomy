package org.skysongdev.skysongEconomy.wiki;

import java.time.Duration;

/** Where {@link PublishScheduler} runs its timer and its publishes: one background thread. */
public interface Worker {
    /** A task waiting to run. */
    @FunctionalInterface
    interface Pending {
        /** Stops it from running, if it hasn't started. */
        void cancel();
    }

    /** Runs the task on the background thread after the delay. */
    Pending later(Duration delay, Runnable task);

    /** Runs the task on the background thread, after the tasks already waiting. */
    void now(Runnable task);

    /** Stops the thread: waiting tasks are dropped and a running one is interrupted, for at most {@code wait}. */
    void close(Duration wait);
}
