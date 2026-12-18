package racing.integration;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.stream.IntStream;

import racing.config.RaceConfig;
import racing.model.CarStatus;
import racing.scheduler.RoundRobinScheduler;
import racing.state.RaceState;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RaceConcurrencyStressTest {
    @Test
    void manyCarsCompleteTinyQuantumTurnsWithoutLostUpdatesOrWorkerFailures() throws InterruptedException {
        int carCount = 32;
        RaceConfig config = new RaceConfig(
                carCount,
                1,
                RaceConfig.TICK_MS,
                Collections.nCopies(carCount, 1)
        );
        RaceState state = new RaceState(config);
        RoundRobinScheduler scheduler = new RoundRobinScheduler(state, ignored -> { });

        scheduler.run();

        assertTrue(state.isRaceFinished());
        assertEquals(carCount, state.turnNumber());
        assertEquals(IntStream.rangeClosed(1, carCount).boxed().toList(), state.finishOrder());
        assertTrue(state.carSnapshots().stream().allMatch(car -> car.position() == 1));
        assertTrue(state.carSnapshots().stream().allMatch(car -> car.status() == CarStatus.FINISHED));
        assertTrue(scheduler.workerFailures().isEmpty());
        assertTrue(scheduler.allWorkersTerminated());
    }
}