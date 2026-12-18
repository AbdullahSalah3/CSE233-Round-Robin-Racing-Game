package racing.scheduler;

import org.junit.jupiter.api.Test;

import java.util.List;

import racing.config.RaceConfig;
import racing.model.CarStatus;
import racing.scheduler.RoundRobinScheduler;
import racing.state.RaceState;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoundRobinSchedulerTest {
    @Test
    void schedulesCarsInCyclicOrderAndJoinsWorkers() throws InterruptedException {
        RaceState state = new RaceState(config(20, 10, 10, 10));
        RoundRobinScheduler scheduler = new RoundRobinScheduler(state, ignored -> { });

        scheduler.run();

        assertEquals(List.of(1, 2, 3, 1, 2, 3), scheduler.scheduleHistory());
        assertEquals(2, state.cycleNumber());
        assertEquals(6, state.turnNumber());
        assertTrue(state.isRaceFinished());
        assertTrue(scheduler.allWorkersTerminated());
    }

    @Test
    void skipsEarlyFinisherInLaterCycles() throws InterruptedException {
        RaceState state = new RaceState(config(30, 30, 10, 10));
        RoundRobinScheduler scheduler = new RoundRobinScheduler(state, ignored -> { });

        scheduler.run();

        assertEquals(List.of(1, 2, 3, 2, 3, 2, 3), scheduler.scheduleHistory());
        assertEquals(List.of(1, 2, 3), state.finishOrder());
        assertEquals(3, state.cycleNumber());
        assertEquals(7, state.turnNumber());
        assertTrue(scheduler.allWorkersTerminated());
        assertEquals(CarStatus.FINISHED, state.carSnapshots().get(0).status());
        assertFalse(state.isRaceStopped());
    }

    @Test
    void stopsSchedulingWhenEveryCarHasFinished() throws InterruptedException {
        RaceState state = new RaceState(config(10, 10, 10, 10));
        RoundRobinScheduler scheduler = new RoundRobinScheduler(state, ignored -> { });

        scheduler.run();

        assertTrue(state.isRaceFinished());
        assertEquals(List.of(1, 2, 3), scheduler.scheduleHistory());
        assertEquals(3, state.turnNumber());
        assertTrue(scheduler.allWorkersTerminated());
    }

    @Test
    void schedulerCannotBeRunTwice() throws InterruptedException {
        RoundRobinScheduler scheduler = new RoundRobinScheduler(
                new RaceState(config(10, 10, 10, 10)), ignored -> { }
        );
        scheduler.run();

        assertThrows(IllegalStateException.class, scheduler::run);
    }

    private static RaceConfig config(int distance, int... speeds) {
        return new RaceConfig(speeds.length, distance, RaceConfig.TICK_MS, List.of(speeds[0], speeds[1], speeds[2]));
    }
}