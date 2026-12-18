package racing.scheduler;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import racing.bonus.WeatherThread;
import racing.model.CarStatus;
import racing.model.RaceResult;
import racing.state.RaceState;
import racing.ui.TrackRenderer;
import racing.worker.CarWorker;

public final class RoundRobinScheduler {
    private final RaceState raceState;
    private final TrackRenderer trackRenderer = new TrackRenderer();
    private final Consumer<String> output;
    private final List<Thread> workerThreads;
    private final Thread weatherThread;
    private final List<Thread> managedThreads;
    private final List<Integer> scheduleHistory = new CopyOnWriteArrayList<>();
    private final List<Throwable> workerFailures = new CopyOnWriteArrayList<>();
    private final AtomicBoolean started = new AtomicBoolean();
    // Prevents shutdown from missing worker threads that are about to be started.
    private final Object lifecycleLock = new Object();
    private boolean stopRequested;
    private boolean winnerAnnounced;

    public RoundRobinScheduler(RaceState raceState) {
        this(raceState, System.out::println);
    }

    public RoundRobinScheduler(RaceState raceState, Consumer<String> output) {
        this.raceState = Objects.requireNonNull(raceState, "raceState");
        this.output = Objects.requireNonNull(output, "output");
        List<Thread> threads = new ArrayList<>(raceState.carSnapshots().size());
        for (int carIndex = 0; carIndex < raceState.carSnapshots().size(); carIndex++) {
            int carId = carIndex + 1;
            Thread worker = new Thread(new CarWorker(raceState, carIndex), "car-" + carId);
            worker.setUncaughtExceptionHandler((thread, failure) -> workerFailures.add(failure));
            threads.add(worker);
        }
        workerThreads = List.copyOf(threads);
        if (raceState.config().weatherEnabled()) {
            weatherThread = new Thread(new WeatherThread(raceState), "race-weather");
            weatherThread.setUncaughtExceptionHandler((thread, failure) -> workerFailures.add(failure));
        } else {
            weatherThread = null;
        }
        List<Thread> allThreads = new ArrayList<>(workerThreads);
        if (weatherThread != null) {
            allThreads.add(weatherThread);
        }
        managedThreads = List.copyOf(allThreads);
    }

    public void run() throws InterruptedException {
        if (!started.compareAndSet(false, true)) {
            throw new IllegalStateException("A scheduler can run only once.");
        }

        try {
            startWorkers();
            scheduleTurns();
            joinWorkers();
            if (!workerFailures.isEmpty()) {
                throw new IllegalStateException("A car worker failed.", workerFailures.get(0));
            }
            output.accept(RaceResult.from(
                    raceState.carSnapshots(), raceState.isRaceFinished(), raceState.isRaceStopped()
            ).formatFinalResults());
        } catch (InterruptedException exception) {
            requestStop();
            joinWorkersUninterruptibly();
            output.accept(RaceResult.from(
                    raceState.carSnapshots(), raceState.isRaceFinished(), raceState.isRaceStopped()
            ).formatFinalResults());
            Thread.currentThread().interrupt();
            throw exception;
        } catch (RuntimeException exception) {
            requestStop();
            joinWorkersUninterruptibly();
            throw exception;
        }
    }

    public void requestStop() {
        synchronized (lifecycleLock) {
            stopRequested = true;
            raceState.stopRace();
            interruptWorkers();
        }
    }

    public void stopAndWait() {
        requestStop();
        joinWorkersUninterruptibly();
    }

    public List<Integer> scheduleHistory() {
        return List.copyOf(scheduleHistory);
    }

    public boolean allWorkersTerminated() {
        return managedThreads.stream().noneMatch(Thread::isAlive);
    }

    public List<Throwable> workerFailures() {
        return List.copyOf(workerFailures);
    }

    private void startWorkers() {
        synchronized (lifecycleLock) {
            if (stopRequested) {
                return;
            }
            for (Thread worker : workerThreads) {
                worker.start();
            }
            if (weatherThread != null) {
                weatherThread.start();
            }
        }
    }

    private void scheduleTurns() throws InterruptedException {
        while (!raceState.isRaceOver()) {
            raceState.advanceCycle();
            for (int carIndex = 0; carIndex < workerThreads.size(); carIndex++) {
                if (raceState.isRaceOver()) {
                    return;
                }
                if (raceState.carSnapshots().get(carIndex).status() == CarStatus.FINISHED) {
                    continue;
                }

                raceState.grantTurn(carIndex);
                scheduleHistory.add(carIndex + 1);
                raceState.awaitTurnCompletion(carIndex);
                output.accept(trackRenderer.render(raceState, carIndex + 1));
                RaceResult result = RaceResult.from(
                        raceState.carSnapshots(), raceState.isRaceFinished(), raceState.isRaceStopped()
                );
                if (!winnerAnnounced && result.winner().isPresent()) {
                    output.accept(result.formatWinnerAnnouncement());
                    winnerAnnounced = true;
                }
            }
        }
    }

    private void joinWorkers() throws InterruptedException {
        for (Thread worker : managedThreads) {
            worker.join();
        }
    }

    private void joinWorkersUninterruptibly() {
        boolean interrupted = false;
        for (Thread worker : managedThreads) {
            while (worker.isAlive()) {
                try {
                    worker.join();
                } catch (InterruptedException exception) {
                    interrupted = true;
                    raceState.stopRace();
                    interruptWorkers();
                }
            }
        }
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private void interruptWorkers() {
        for (Thread worker : managedThreads) {
            if (worker.isAlive()) {
                worker.interrupt();
            }
        }
    }
}