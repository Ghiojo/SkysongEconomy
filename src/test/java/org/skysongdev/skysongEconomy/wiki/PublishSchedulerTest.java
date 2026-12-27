package org.skysongdev.skysongEconomy.wiki;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.prices.PriceExpression;
import org.skysongdev.skysongEconomy.prices.PriceSettings;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PublishSchedulerTest {
    private static final Duration DELAY = Duration.ofSeconds(60);

    /** Runs nothing until the test says so; timers wait for {@link #elapse}. */
    private static final class ManualWorker implements Worker {
        private final List<Timer> timers = new ArrayList<>();
        private final Deque<Runnable> queue = new ArrayDeque<>();
        private Duration now = Duration.ZERO;
        private Duration closedWith;

        private static final class Timer {
            private final Duration due;
            private final Runnable task;
            private boolean cancelled;

            private Timer(Duration due, Runnable task) {
                this.due = due;
                this.task = task;
            }
        }

        @Override
        public Pending later(Duration delay, Runnable task) {
            Timer timer = new Timer(now.plus(delay), task);
            timers.add(timer);
            return () -> timer.cancelled = true;
        }

        @Override
        public void now(Runnable task) {
            queue.add(task);
        }

        @Override
        public void close(Duration wait) {
            closedWith = wait;
            queue.clear();
        }

        void elapse(Duration time) {
            now = now.plus(time);
            for (Timer timer : List.copyOf(timers)) {
                if (!timer.cancelled && timer.due.compareTo(now) <= 0) {
                    timers.remove(timer);
                    timer.task.run();
                }
            }
            runQueue();
        }

        void runQueue() {
            while (!queue.isEmpty()) {
                queue.poll().run();
            }
        }
    }

    private final Map<String, PriceExpression> database = new HashMap<>();
    private final FakeStore store = new FakeStore();
    private final ManualWorker worker = new ManualWorker();
    private int snapshotsTaken;
    private final PublishScheduler scheduler = new PublishScheduler(DELAY, () -> {
        snapshotsTaken++;
        return new PriceSnapshot(database, new PriceSettings(1));
    }, new WikiPublisher(store, warning -> { }), Runnable::run, worker, Logger.getAnonymousLogger());

    private void setPrice(String id, String expression) {
        database.put(id, PriceExpression.parse(expression));
        scheduler.changed();
    }

    @Test
    void severalQuickChangesMakeOnePublish() {
        setPrice("coal", "1");
        worker.elapse(Duration.ofSeconds(30));
        setPrice("copper_ore", "4");
        worker.elapse(Duration.ofSeconds(30));
        setPrice("iron_ore", "5");
        worker.elapse(Duration.ofSeconds(59));
        assertEquals(0, snapshotsTaken);
        assertTrue(store.puts.isEmpty());

        worker.elapse(Duration.ofSeconds(1));
        assertEquals(1, snapshotsTaken);
        assertEquals(List.of("c.json", "i.json"), store.puts);
        assertEquals("{\n\"coal\":1,\n\"copper_ore\":4\n}\n", store.files.get("c.json"));
    }

    @Test
    void publishingNowSkipsTheWaitAndReplies() {
        setPrice("coal", "1");
        List<PublishResult> replies = new ArrayList<>();
        scheduler.publishNow(replies::add);
        worker.runQueue();
        assertEquals(List.of(PublishResult.done(1, 0)), replies);

        // The timer the change started was cancelled.
        worker.elapse(DELAY);
        assertEquals(1, snapshotsTaken);
    }

    @Test
    void closingDropsThePendingPublishAndWaitsAFewSeconds() {
        setPrice("coal", "1");
        scheduler.close();
        worker.elapse(DELAY);
        assertEquals(0, snapshotsTaken);
        assertEquals(PublishScheduler.SHUTDOWN_WAIT, worker.closedWith);

        scheduler.changed();
        scheduler.publishNow(result -> { });
        worker.elapse(DELAY);
        assertEquals(0, snapshotsTaken);
    }
}
