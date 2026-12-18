package racing.worker;

import java.util.Objects;

import racing.config.RaceConfig;
import racing.state.RaceState;

/** A car thread that sleeps only for simulated movement and waits on RaceState conditions otherwise. */
public final class CarWorker implements Runnable {
    private final RaceState raceState;
    private final int carIndex;

    public CarWorker(RaceState raceState, int carIndex) {
        this.raceState = Objects.requireNonNull(raceState, "raceState");
        if (carIndex < 0 || carIndex >= raceState.carSnapshots().size()) {
            throw new IndexOutOfBoundsException("No car at index " + carIndex + ".");
        }
        this.carIndex = carIndex;
    }

    @Override
    public void run() {
        while (true) {
            if (Thread.currentThread().isInterrupted()) {
                stopAfterInterruptedWait();
                return;
            }
            boolean turnGranted;
            try {
                turnGranted = raceState.awaitTurn(carIndex);
            } catch (InterruptedException exception) {
                stopAfterInterruptedWait();
                return;
            }
            if (!turnGranted) {
                return;
            }

            try {
                for (int tick = 0; tick < raceState.config().ticksPerTurn(); tick++) {
                    if (!raceState.shouldContinueTurn(carIndex)) {
                        break;
                    }

                    // RaceState has released its lock before this simulated movement delay.
                    Thread.sleep(RaceConfig.TICK_MS);
                    if (!raceState.shouldContinueTurn(carIndex)
                            || raceState.moveOneTick(carIndex)) {
                        break;
                    }
                }
            } catch (InterruptedException exception) {
                raceState.stopRace();
                Thread.currentThread().interrupt();
                return;
            } catch (RuntimeException exception) {
                raceState.stopRace();
                throw exception;
            } finally {
                raceState.completeTurn(carIndex);
            }
        }
    }

    private void stopAfterInterruptedWait() {
        raceState.stopRace();
        if (Integer.valueOf(carIndex + 1).equals(raceState.activeCarId())) {
            raceState.completeTurn(carIndex);
        }
        Thread.currentThread().interrupt();
    }
}