package racing.state;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

import racing.config.RaceConfig;
import racing.model.Car;
import racing.model.CarSnapshot;
import racing.model.CarStatus;
import racing.model.RaceEvent;
import racing.model.WeatherCondition;

/**
 * Owns mutable race data. The lock protects every car's mutable fields and all scheduler state;
 * callers receive immutable snapshots rather than references to the mutable car collection.
 */
public final class RaceState {
    private final RaceConfig config;
    private final ReentrantLock lock = new ReentrantLock();
    private final Condition[] turnGranted;
    private final Condition turnDone;
    private final Condition weatherTimer;
    private final List<Car> cars;
    private final List<Integer> finishOrder = new ArrayList<>();
    private final RaceEvent[] pendingEvents;

    private int activeCarIndex = -1;
    private long cycleNumber;
    private long turnNumber;
    private boolean raceFinished;
    private boolean raceStopped;
    private WeatherCondition weatherCondition = WeatherCondition.CLEAR;
    private WeatherCondition lastTurnWeatherCondition = WeatherCondition.CLEAR;
    private long weatherUpdateCount;

    public RaceState(RaceConfig config) {
        this.config = Objects.requireNonNull(config, "config");
        List<Car> raceCars = new ArrayList<>(config.carCount());
        for (int index = 0; index < config.carCount(); index++) {
            int id = index + 1;
            raceCars.add(new Car(id, "Car " + id, config.baseSpeeds().get(index)));
        }
        cars = List.copyOf(raceCars);

        // Each worker has a private start condition; the scheduler uses one condition for turn completion.
        turnGranted = new Condition[config.carCount()];
        for (int index = 0; index < turnGranted.length; index++) {
            turnGranted[index] = lock.newCondition();
        }
        turnDone = lock.newCondition();
        weatherTimer = lock.newCondition();
        pendingEvents = new RaceEvent[config.carCount()];
        Arrays.fill(pendingEvents, RaceEvent.NONE);
    }

    public RaceConfig config() {
        return config;
    }

    public List<CarSnapshot> carSnapshots() {
        lock.lock();
        try {
            List<CarSnapshot> snapshots = new ArrayList<>(cars.size());
            for (Car car : cars) {
                int finishIndex = finishOrder.indexOf(car.id());
                int finishingRank = finishIndex < 0 ? 0 : finishIndex + 1;
                snapshots.add(new CarSnapshot(
                        car.id(), car.name(), car.baseSpeed(), car.position(), car.status(), finishingRank
                ));
            }
            return List.copyOf(snapshots);
        } finally {
            lock.unlock();
        }
    }

    public List<Integer> finishOrder() {
        lock.lock();
        try {
            return List.copyOf(finishOrder);
        } finally {
            lock.unlock();
        }
    }

    public long cycleNumber() {
        lock.lock();
        try {
            return cycleNumber;
        } finally {
            lock.unlock();
        }
    }

    public long turnNumber() {
        lock.lock();
        try {
            return turnNumber;
        } finally {
            lock.unlock();
        }
    }

    public Integer activeCarId() {
        lock.lock();
        try {
            return activeCarIndex < 0 ? null : cars.get(activeCarIndex).id();
        } finally {
            lock.unlock();
        }
    }

    public boolean isRaceFinished() {
        lock.lock();
        try {
            return raceFinished;
        } finally {
            lock.unlock();
        }
    }

    public boolean isRaceStopped() {
        lock.lock();
        try {
            return raceStopped;
        } finally {
            lock.unlock();
        }
    }

    public boolean isRaceOver() {
        lock.lock();
        try {
            return isRaceOverLocked();
        } finally {
            lock.unlock();
        }
    }

    public WeatherCondition weatherCondition() {
        lock.lock();
        try {
            return weatherCondition;
        } finally {
            lock.unlock();
        }
    }

    public WeatherCondition lastTurnWeatherCondition() {
        lock.lock();
        try {
            return lastTurnWeatherCondition;
        } finally {
            lock.unlock();
        }
    }

    public long weatherUpdateCount() {
        lock.lock();
        try {
            return weatherUpdateCount;
        } finally {
            lock.unlock();
        }
    }

    /** Waits for the next weather interval without polling or sleeping. */
    public boolean awaitWeatherInterval(long intervalMs) throws InterruptedException {
        if (intervalMs <= 0) {
            throw new IllegalArgumentException("Weather update interval must be positive.");
        }
        long remainingNanos = TimeUnit.MILLISECONDS.toNanos(intervalMs);
        lock.lockInterruptibly();
        try {
            while (!isRaceOverLocked() && remainingNanos > 0) {
                remainingNanos = weatherTimer.awaitNanos(remainingNanos);
            }
            return !isRaceOverLocked();
        } finally {
            lock.unlock();
        }
    }

    public boolean awaitWeatherUpdate(long previousCount, long timeoutMs) throws InterruptedException {
        if (timeoutMs <= 0) {
            throw new IllegalArgumentException("Weather update timeout must be positive.");
        }
        long remainingNanos = TimeUnit.MILLISECONDS.toNanos(timeoutMs);
        lock.lockInterruptibly();
        try {
            while (weatherUpdateCount <= previousCount && !isRaceOverLocked() && remainingNanos > 0) {
                remainingNanos = weatherTimer.awaitNanos(remainingNanos);
            }
            return weatherUpdateCount > previousCount;
        } finally {
            lock.unlock();
        }
    }

    public void updateWeather(WeatherCondition nextWeather, int fallbackCarIndex, RaceEvent event) {
        Objects.requireNonNull(nextWeather, "nextWeather");
        Objects.requireNonNull(event, "event");
        checkCarIndex(fallbackCarIndex);
        lock.lock();
        try {
            if (!config.weatherEnabled()) {
                throw new IllegalStateException("Weather bonus is disabled for this race.");
            }
            if (isRaceOverLocked()) {
                return;
            }
            weatherCondition = nextWeather;
            if (event != RaceEvent.NONE) {
                int targetCarIndex = activeCarIndex >= 0 ? activeCarIndex : fallbackCarIndex;
                // Preserve pending events until the target car consumes them on its next movement tick.
                if (pendingEvents[targetCarIndex] == RaceEvent.NONE) {
                    pendingEvents[targetCarIndex] = event;
                }
            }
            weatherUpdateCount++;
            signalAllWorkers();
            weatherTimer.signalAll();
        } finally {
            lock.unlock();
        }
    }

    /**
     * Waits for this car's turn. The predicate and wait share the lock, so a signal cannot be lost;
     * the loop is required because a condition wait may wake spuriously.
     */
    public boolean awaitTurn(int carIndex) throws InterruptedException {
        checkCarIndex(carIndex);
        lock.lockInterruptibly();
        try {
            while (activeCarIndex != carIndex && !isRaceOverLocked()) {
                turnGranted[carIndex].await();
            }
            return activeCarIndex == carIndex;
        } finally {
            lock.unlock();
        }
    }

    /** The scheduler calls this while granting a turn; state changes precede the condition signal. */
    public void grantTurn(int carIndex) {
        checkCarIndex(carIndex);
        lock.lock();
        try {
            if (isRaceOverLocked()) {
                throw new IllegalStateException("The race is over.");
            }
            if (activeCarIndex >= 0) {
                throw new IllegalStateException("A car already owns the active turn.");
            }
            Car car = cars.get(carIndex);
            car.beginTurn();
            lastTurnWeatherCondition = weatherCondition;
            activeCarIndex = carIndex;
            turnNumber++;
            turnGranted[carIndex].signal();
        } finally {
            lock.unlock();
        }
    }

    /** Moves an active car by one tick while holding the shared-state lock. */
    public boolean moveOneTick(int carIndex) {
        checkCarIndex(carIndex);
        lock.lock();
        try {
            requireActiveCar(carIndex);
            if (raceStopped) {
                return false;
            }
            Car car = cars.get(carIndex);
            long movementUnits = config.weatherEnabled()
                    ? lastTurnWeatherCondition.adjustSpeed(car.baseSpeed())
                    : car.baseSpeed();
            if (config.weatherEnabled()) {
                RaceEvent event = pendingEvents[carIndex];
                pendingEvents[carIndex] = RaceEvent.NONE;
                if (event == RaceEvent.OBSTACLE) {
                    movementUnits = 0;
                } else if (event == RaceEvent.BOOST) {
                    movementUnits += car.baseSpeed();
                }
            }
            car.moveOneTick(config.finishLineDistance(), movementUnits);
            if (car.status() == CarStatus.FINISHED) {
                finishOrder.add(car.id());
                if (finishOrder.size() == cars.size()) {
                    raceFinished = true;
                    releaseBlockedCars();
                    signalAllWorkers();
                    weatherTimer.signalAll();
                }
                return true;
            }
            return false;
        } finally {
            lock.unlock();
        }
    }

    public boolean shouldContinueTurn(int carIndex) {
        checkCarIndex(carIndex);
        lock.lock();
        try {
            return activeCarIndex == carIndex && !isRaceOverLocked()
                    && cars.get(carIndex).status() == CarStatus.RUNNING;
        } finally {
            lock.unlock();
        }
    }

    /** Called by the active worker after movement or a clean early stop. */
    public void completeTurn(int carIndex) {
        checkCarIndex(carIndex);
        lock.lock();
        try {
            requireActiveCar(carIndex);
            cars.get(carIndex).completeTurn();
            activeCarIndex = -1;
            turnDone.signalAll();
        } finally {
            lock.unlock();
        }
    }

    /** The scheduler waits on a predicate so completion signals cannot be lost. */
    public void awaitTurnCompletion(int carIndex) throws InterruptedException {
        checkCarIndex(carIndex);
        lock.lockInterruptibly();
        try {
            while (activeCarIndex == carIndex) {
                turnDone.await();
            }
        } finally {
            lock.unlock();
        }
    }

    public void advanceCycle() {
        lock.lock();
        try {
            if (!isRaceOverLocked()) {
                cycleNumber++;
            }
        } finally {
            lock.unlock();
        }
    }

    /** Wakes all blocked workers; an active worker observes the stop flag and completes its turn. */
    public void stopRace() {
        lock.lock();
        try {
            if (raceFinished) {
                return;
            }
            raceStopped = true;
            releaseBlockedCars();
            signalAllWorkers();
            turnDone.signalAll();
            weatherTimer.signalAll();
        } finally {
            lock.unlock();
        }
    }

    private boolean isRaceOverLocked() {
        return raceFinished || raceStopped;
    }

    private void releaseBlockedCars() {
        for (Car car : cars) {
            car.releaseBlocked();
        }
    }

    private void signalAllWorkers() {
        for (Condition condition : turnGranted) {
            condition.signalAll();
        }
    }

    private void requireActiveCar(int carIndex) {
        if (activeCarIndex != carIndex) {
            throw new IllegalStateException("Only the active car may update the race state.");
        }
    }

    private void checkCarIndex(int carIndex) {
        if (carIndex < 0 || carIndex >= cars.size()) {
            throw new IndexOutOfBoundsException("No car at index " + carIndex + ".");
        }
    }

}