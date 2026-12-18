package racing.model;

import org.junit.jupiter.api.Test;

import racing.model.Car;
import racing.model.CarStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CarTest {
    @Test
    void startsAtZeroAndCannotMoveBeforeItsTurn() {
        Car car = new Car(1, "Car 1", 4);

        assertEquals(0, car.position());
        assertEquals(CarStatus.WAITING, car.status());
        assertThrows(IllegalStateException.class, () -> car.moveOneTick(100));
    }

    @Test
    void advancesByBaseSpeedOnlyDuringRunningTurn() {
        Car car = new Car(1, "Car 1", 4);
        car.beginTurn();
        car.moveOneTick(100);
        car.moveOneTick(100);
        car.completeTurn();

        assertEquals(8, car.position());
        assertEquals(CarStatus.WAITING, car.status());
    }

    @Test
    void becomesFinishedOnOrBeyondFinishLineAndCannotMoveAgain() {
        Car car = new Car(1, "Car 1", 6);
        car.beginTurn();
        car.moveOneTick(10);
        car.moveOneTick(10);
        car.completeTurn();

        assertEquals(12, car.position());
        assertEquals(CarStatus.FINISHED, car.status());
        assertThrows(IllegalStateException.class, car::beginTurn);
        assertThrows(IllegalStateException.class, () -> car.moveOneTick(10));
    }

    @Test
    void blockedCarCanResumeWhenGrantedATurn() {
        Car car = new Car(1, "Car 1", 3);
        car.markBlocked();
        assertEquals(CarStatus.BLOCKED, car.status());
        car.beginTurn();
        car.moveOneTick(20);

        assertEquals(3, car.position());
        assertEquals(CarStatus.RUNNING, car.status());
    }

    @Test
    void rejectsInvalidCarProperties() {
        assertThrows(IllegalArgumentException.class, () -> new Car(0, "Car 1", 1));
        assertThrows(IllegalArgumentException.class, () -> new Car(1, "  ", 1));
        assertThrows(IllegalArgumentException.class, () -> new Car(1, "Car 1", 0));
    }
}