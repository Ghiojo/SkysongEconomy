package org.skysongdev.skysongEconomy.wiki;

import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Decides when prices are published: a while after the last change, so many {@code /skyeco ledger}
 * commands in a row make one publish, or at once when staff ask.
 * <p>
 * The snapshot is taken on the main thread, because the price database lives there. Working the
 * values out and talking to GitHub happen on the {@link Worker}, one publish at a time.
 * Call {@link #changed()} and {@link #publishNow} on the main thread.
 */
public final class PublishScheduler implements AutoCloseable {
    /** How long shutdown waits for a publish in flight. */
    static final Duration SHUTDOWN_WAIT = Duration.ofSeconds(3);

    private final Duration delay;
    private final Supplier<PriceSnapshot> snapshots;
    private final WikiPublisher publisher;
    private final Executor mainThread;
    private final Worker worker;
    private final Logger logger;
    private Worker.@Nullable Pending pending;
    private boolean closed;

    /**
     * @param delay      how long after the last change to publish
     * @param snapshots  copies the price database; called on the main thread
     * @param mainThread runs a task on the main thread
     * @param worker     the background thread
     */
    public PublishScheduler(Duration delay, Supplier<PriceSnapshot> snapshots, WikiPublisher publisher,
                            Executor mainThread, Worker worker, Logger logger) {
        this.delay = Objects.requireNonNull(delay, "delay");
        this.snapshots = Objects.requireNonNull(snapshots, "snapshots");
        this.publisher = Objects.requireNonNull(publisher, "publisher");
        this.mainThread = Objects.requireNonNull(mainThread, "mainThread");
        this.worker = Objects.requireNonNull(worker, "worker");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** A price changed: publish after the delay, starting the wait again if one was already waiting. */
    public void changed() {
        if (closed) {
            return;
        }
        cancelPending();
        pending = worker.later(delay, () -> mainThread.execute(this::publishFromTimer));
    }

    /**
     * Publishes now, without waiting for the delay; a publish already running finishes first.
     *
     * @param reply told how it went, on the main thread
     */
    public void publishNow(Consumer<PublishResult> reply) {
        if (closed) {
            return;
        }
        cancelPending();
        PriceSnapshot snapshot = snapshots.get();
        worker.now(() -> {
            PublishResult result = publish(snapshot);
            mainThread.execute(() -> reply.accept(result));
        });
    }

    /** Stops the timer and the background thread, waiting a few seconds at most for a publish in flight. */
    @Override
    public void close() {
        closed = true;
        cancelPending();
        worker.close(SHUTDOWN_WAIT);
    }

    /** On the main thread, when the delay is over. */
    private void publishFromTimer() {
        if (closed) {
            return;
        }
        pending = null;
        PriceSnapshot snapshot = snapshots.get();
        worker.now(() -> publish(snapshot));
    }

    /** On the worker. */
    private PublishResult publish(PriceSnapshot snapshot) {
        PublishResult result = publisher.publish(snapshot);
        switch (result.outcome()) {
            case PUBLISHED -> logger.info("Wiki prices published: " + result.describe());
            case UP_TO_DATE -> logger.fine("Wiki prices are " + result.describe());
            case NO_PRICES -> logger.warning("Wiki prices were " + result.describe()
                    + " (is the database reachable?)");
            case FAILED -> logger.warning("Publishing wiki prices " + result.describe()
                    + "; it is tried again at the next price change");
        }
        return result;
    }

    private void cancelPending() {
        if (pending != null) {
            pending.cancel();
            pending = null;
        }
    }
}
