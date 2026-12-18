package racing.state;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import racing.config.RaceConfig;
import racing.model.CarSnapshot;
import racing.model.CarStatus;
import racing.state.RaceState;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RaceStateTest {
    @Test
    void initializesUniqueCarsAndReturnsImmutableSnapshots() {
        RaceState state = new RaceState(config(100, 2, 4, 6));

        List<CarSnapshot> cars = state.carSnapshots();
        assertEquals(List.of(1, 2, 3), cars.stream().map(CarSnapshot::id).toList());
        assertEquals(List.of("Car 1", "Car 2", "Car 3"), cars.stream().map(CarSnapshot::name).toList());
        assertEquals(List.of(CarStatus.WAITING, CarStatus.WAITING, CarStatus.WAITING),
                cars.stream().map(CarSnapshot::status).toList());
        assertThrows(UnsupportedOperationException.class, () -> cars.add(cars.get(0)));
    }

    @Test
    void allowsOnlyTheActiveCarToMoveAndTracksTurns() {
        RaceState state = new RaceState(config(100, 2, 4, 6));
        state.grantTurn(0);

        assertEquals(1, state.activeCarId());
        assertEquals(1, state.turnNumber());
        assertThrows(IllegalStateException.class, () -> state.grantTurn(1));
        assertThrows(IllegalStateException.class, () -> state.moveOneTick(1));
        assertFalse(state.moveOneTick(0));
        state.completeTurn(0);
        state.advanceCycle();

        assertEquals(CarStatus.WAITING, state.carSnapshots().get(0).status());
        assertNull(state.activeCarId());
        assertEquals(1, state.cycleNumber());
    }

    @Test
    void recordsFinishRankAndNeverGrantsFinishedCarAnotherTurn() {
        RaceState state = new RaceState(config(10, 6, 8, 9));
        state.grantTurn(0);
        assertFalse(state.moveOneTick(0));
        assertTrue(state.moveOneTick(0));
        state.completeTurn(0);

        CarSnapshot firstCar = state.carSnapshots().get(0);
        assertEquals(CarStatus.FINISHED, firstCar.status());
        assertEquals(1, firstCar.finishingRank());
        assertEquals(List.of(1), state.finishOrder());
        assertThrows(IllegalStateException.class, () -> state.grantTurn(0));
    }

    @Test
    void marksRaceFinishedAfterEveryCarCrosses() {
        RaceState state = new RaceState(config(1, 1, 1, 1));

        for (int carIndex = 0; carIndex < 3; carIndex++) {
            state.grantTurn(carIndex);
            assertTrue(state.moveOneTick(carIndex));
            state.completeTurn(carIndex);
        }

        assertTrue(state.isRaceFinished());
        assertTrue(state.isRaceOver());
        assertEquals(List.of(1, 2, 3), state.finishOrder());
    }

    @Test
    void conditionWaiterReceivesTurnAndCompletesWithoutLostSignal() throws Exception {
        RaceState state = new RaceState(config(100, 2, 4, 6));
        CountDownLatch started = new CountDownLatch(1);
        AtomicBoolean granted = new AtomicBoolean();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread worker = new Thread(() -> {
            started.countDown();
            try {
                granted.set(state.awaitTurn(1));
            } catch (Throwable throwable) {
                failure.set(throwable);
            }
        });
        worker.start();

        try {
            assertTrue(started.await(2, TimeUnit.SECONDS));
            state.grantTurn(1);
            worker.join(TimeUnit.SECONDS.toMillis(2));
            assertFalse(worker.isAlive());
            assertNull(failure.get());
            assertTrue(granted.get());
        } finally {
            state.stopRace();
            worker.interrupt();
            worker.join(TimeUnit.SECONDS.toMillis(2));
        }
        state.completeTurn(1);
    }

    @Test
    void stoppingRaceReleasesBlockedWorkers() throws Exception {
        RaceState state = new RaceState(config(100, 2, 4, 6));
        CountDownLatch started = new CountDownLatch(1);
        AtomicBoolean granted = new AtomicBoolean(true);
        Thread worker = new Thread(() -> {
            started.countDown();
            try {
                granted.set(state.awaitTurn(2));
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        });
        worker.start();

        try {
            assertTrue(started.await(2, TimeUnit.SECONDS));
            state.stopRace();
            worker.join(TimeUnit.SECONDS.toMillis(2));
            assertFalse(worker.isAlive());
            assertFalse(granted.get());
            assertEquals(CarStatus.WAITING, state.carSnapshots().get(2).status());
        } finally {
            worker.interrupt();
            worker.join(TimeUnit.SECONDS.toMillis(2));
        }
    }

    private static RaceConfig config(int distance, int... speeds) {
        return new RaceConfig(speeds.length, distance, RaceConfig.TICK_MS, Arrays.stream(speeds).boxed().toList());
    }
}