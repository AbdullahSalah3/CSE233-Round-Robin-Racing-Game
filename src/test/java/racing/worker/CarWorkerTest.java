package racing.worker;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.TimeUnit;

import racing.config.RaceConfig;
import racing.model.CarSnapshot;
import racing.model.CarStatus;
import racing.state.RaceState;
import racing.worker.CarWorker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CarWorkerTest {
    @Test
    void movesOncePerConfiguredTickDuringItsGrantedTurn() throws InterruptedException {
        RaceState state = new RaceState(config(100, 300, 1, 2, 3));
        Thread worker = new Thread(new CarWorker(state, 0), "car-worker-test");
        worker.start();

        try {
            state.grantTurn(0);
            state.awaitTurnCompletion(0);

            assertEquals(3, state.carSnapshots().get(0).position());
            assertEquals(CarStatus.WAITING, state.carSnapshots().get(0).status());
        } finally {
            state.stopRace();
            worker.interrupt();
            worker.join(TimeUnit.SECONDS.toMillis(2));
        }

        assertFalse(worker.isAlive());
    }

    @Test
    void stopsMovementAsSoonAsCarFinishes() throws InterruptedException {
        RaceState state = new RaceState(config(5, 500, 3, 4, 5));
        Thread worker = new Thread(new CarWorker(state, 0), "car-worker-finish-test");
        worker.start();

        try {
            state.grantTurn(0);
            state.awaitTurnCompletion(0);

            CarSnapshot car = state.carSnapshots().get(0);
            assertEquals(6, car.position());
            assertEquals(CarStatus.FINISHED, car.status());
            assertEquals(1, car.finishingRank());
        } finally {
            state.stopRace();
            worker.interrupt();
            worker.join(TimeUnit.SECONDS.toMillis(2));
        }

        assertFalse(worker.isAlive());
    }

    @Test
    void progressPerTurnChangesWithQuantum() throws InterruptedException {
        RaceState oneTickState = new RaceState(config(100, 100, 1, 1, 1));
        RaceState threeTickState = new RaceState(config(100, 300, 1, 1, 1));

        assertEquals(1, runOneTurn(oneTickState));
        assertEquals(3, runOneTurn(threeTickState));
    }

    private static long runOneTurn(RaceState state) throws InterruptedException {
        Thread worker = new Thread(new CarWorker(state, 0), "car-worker-quantum-test");
        worker.start();
        try {
            state.grantTurn(0);
            state.awaitTurnCompletion(0);
            return state.carSnapshots().get(0).position();
        } finally {
            state.stopRace();
            worker.interrupt();
            worker.join(TimeUnit.SECONDS.toMillis(2));
        }
    }

    private static RaceConfig config(int distance, int quantumMs, int... speeds) {
        return new RaceConfig(speeds.length, distance, quantumMs, List.of(speeds[0], speeds[1], speeds[2]));
    }
}