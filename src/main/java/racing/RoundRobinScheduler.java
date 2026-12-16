package racing;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

public final class RoundRobinScheduler {
    private final RaceState raceState;
    private final List<Thread> workerThreads;
    private final List<Integer> scheduleHistory = new CopyOnWriteArrayList<>();
    private final AtomicBoolean started = new AtomicBoolean();

    public RoundRobinScheduler(RaceState raceState) {
        this.raceState = raceState;
        List<Thread> threads = new ArrayList<>(raceState.carSnapshots().size());
        for (int carIndex = 0; carIndex < raceState.carSnapshots().size(); carIndex++) {
            int carId = carIndex + 1;
            threads.add(new Thread(new CarWorker(raceState, carIndex), "car-" + carId));
        }
        workerThreads = List.copyOf(threads);
    }

    public void run() throws InterruptedException {
        if (!started.compareAndSet(false, true)) {
            throw new IllegalStateException("A scheduler can run only once.");
        }

        try {
            startWorkers();
            scheduleTurns();
            joinWorkers();
        } catch (InterruptedException exception) {
            raceState.stopRace();
            interruptWorkers();
            joinWorkersUninterruptibly();
            Thread.currentThread().interrupt();
            throw exception;
        } catch (RuntimeException exception) {
            raceState.stopRace();
            interruptWorkers();
            joinWorkersUninterruptibly();
            throw exception;
        }
    }

    public List<Integer> scheduleHistory() {
        return List.copyOf(scheduleHistory);
    }

    public boolean allWorkersTerminated() {
        return workerThreads.stream().noneMatch(Thread::isAlive);
    }

    private void startWorkers() {
        for (Thread worker : workerThreads) {
            worker.start();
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
            }
        }
    }

    private void joinWorkers() throws InterruptedException {
        for (Thread worker : workerThreads) {
            worker.join();
        }
    }

    private void joinWorkersUninterruptibly() {
        boolean interrupted = false;
        for (Thread worker : workerThreads) {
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
        for (Thread worker : workerThreads) {
            if (worker.isAlive()) {
                worker.interrupt();
            }
        }
    }
}