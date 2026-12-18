package racing.model;

import java.util.Objects;

public final class Car {
    private final int id;
    private final String name;
    private final int baseSpeed;
    private long position;
    private CarStatus status;

    public Car(int id, String name, int baseSpeed) {
        if (id <= 0) {
            throw new IllegalArgumentException("Car ID must be positive.");
        }
        this.name = Objects.requireNonNull(name, "name").trim();
        if (this.name.isEmpty()) {
            throw new IllegalArgumentException("Car name must not be blank.");
        }
        if (baseSpeed <= 0) {
            throw new IllegalArgumentException("Car base speed must be positive.");
        }
        this.id = id;
        this.baseSpeed = baseSpeed;
        this.status = CarStatus.WAITING;
    }

    public int id() {
        return id;
    }

    public String name() {
        return name;
    }

    public int baseSpeed() {
        return baseSpeed;
    }

    public long position() {
        return position;
    }

    public CarStatus status() {
        return status;
    }

    public void markBlocked() {
        if (status != CarStatus.WAITING) {
            throw new IllegalStateException("Only a waiting car can become blocked.");
        }
        status = CarStatus.BLOCKED;
    }

    public void releaseBlocked() {
        if (status == CarStatus.BLOCKED) {
            status = CarStatus.WAITING;
        }
    }

    public void beginTurn() {
        if (status != CarStatus.WAITING && status != CarStatus.BLOCKED) {
            throw new IllegalStateException("Only a waiting car can start a turn.");
        }
        status = CarStatus.RUNNING;
    }

    public void moveOneTick(int finishLineDistance) {
        moveOneTick(finishLineDistance, baseSpeed);
    }

    public void moveOneTick(int finishLineDistance, long movementUnits) {
        if (status != CarStatus.RUNNING) {
            throw new IllegalStateException("A car can move only while its turn is running.");
        }
        if (finishLineDistance <= 0) {
            throw new IllegalArgumentException("Finish-line distance must be positive.");
        }
        if (movementUnits < 0) {
            throw new IllegalArgumentException("Movement units must not be negative.");
        }
        position += movementUnits;
        if (position >= finishLineDistance) {
            status = CarStatus.FINISHED;
        }
    }

    public void completeTurn() {
        if (status == CarStatus.FINISHED) {
            return;
        }
        if (status != CarStatus.RUNNING) {
            throw new IllegalStateException("Only a running car can complete a turn.");
        }
        status = CarStatus.WAITING;
    }
}