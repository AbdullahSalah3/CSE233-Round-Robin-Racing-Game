package racing.integration;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import racing.config.RaceConfig;
import racing.scheduler.RoundRobinScheduler;
import racing.state.RaceState;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SafeShutdownTest {
    @Test
    void stopRequestedBeforeRunPreventsStartingWorkers() throws InterruptedException {
        RaceState state = new RaceState(config());
        RoundRobinScheduler scheduler = new RoundRobinScheduler(state, ignored -> { });
        scheduler.requestStop();

        scheduler.run();

        assertTrue(state.isRaceStopped());
        assertTrue(scheduler.allWorkersTerminated());
        assertTrue(scheduler.scheduleHistory().isEmpty());
    }

    @Test
    void externalStopReleasesWorkersAndTerminatesScheduler() throws InterruptedException {
        RaceState state = new RaceState(config());
        CountDownLatch firstTurnRendered = new CountDownLatch(1);
        RoundRobinScheduler scheduler = new RoundRobinScheduler(state, output -> {
            if (output.startsWith("Cycle ")) {
                firstTurnRendered.countDown();
            }
        });
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread schedulerThread = schedulerThread(scheduler, failure);
        schedulerThread.start();

        try {
            assertTrue(firstTurnRendered.await(3, TimeUnit.SECONDS));
            scheduler.requestStop();
            schedulerThread.join(TimeUnit.SECONDS.toMillis(3));

            assertFalse(schedulerThread.isAlive());
            assertNull(failure.get());
            assertTrue(state.isRaceStopped());
            assertNull(state.activeCarId());
            assertTrue(scheduler.allWorkersTerminated());
        } finally {
            scheduler.requestStop();
            schedulerThread.interrupt();
            schedulerThread.join(TimeUnit.SECONDS.toMillis(3));
        }
    }

    @Test
    void interruptingSchedulerStopsAndJoinsEveryCarThread() throws InterruptedException {
        RaceState state = new RaceState(config());
        CountDownLatch firstTurnRendered = new CountDownLatch(1);
        RoundRobinScheduler scheduler = new RoundRobinScheduler(state, output -> {
            if (output.startsWith("Cycle ")) {
                firstTurnRendered.countDown();
            }
        });
        AtomicReference<InterruptedException> interruption = new AtomicReference<>();
        Thread schedulerThread = new Thread(() -> {
            try {
                scheduler.run();
            } catch (InterruptedException exception) {
                interruption.set(exception);
            }
        }, "scheduler-interruption-test");
        schedulerThread.start();

        try {
            assertTrue(firstTurnRendered.await(3, TimeUnit.SECONDS));
            schedulerThread.interrupt();
            schedulerThread.join(TimeUnit.SECONDS.toMillis(3));

            assertFalse(schedulerThread.isAlive());
            assertTrue(interruption.get() != null);
            assertTrue(state.isRaceStopped());
            assertNull(state.activeCarId());
            assertTrue(scheduler.allWorkersTerminated());
        } finally {
            scheduler.requestStop();
            schedulerThread.interrupt();
            schedulerThread.join(TimeUnit.SECONDS.toMillis(3));
        }
    }

    private static Thread schedulerThread(RoundRobinScheduler scheduler, AtomicReference<Throwable> failure) {
        return new Thread(() -> {
            try {
                scheduler.run();
            } catch (Throwable throwable) {
                failure.set(throwable);
            }
        }, "scheduler-stop-test");
    }

    private static RaceConfig config() {
        return new RaceConfig(3, 10_000, RaceConfig.TICK_MS, List.of(1, 2, 3));
    }
}