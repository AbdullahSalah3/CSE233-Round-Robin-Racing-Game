package racing.bonus;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import racing.bonus.WeatherThread;
import racing.config.RaceConfig;
import racing.model.RaceEvent;
import racing.model.WeatherCondition;
import racing.scheduler.RoundRobinScheduler;
import racing.state.RaceState;
import racing.ui.TrackRenderer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeatherThreadTest {
    @Test
    void weatherMultiplierObstacleAndBoostAffectMovement() {
        RaceState state = new RaceState(weatherConfig(100, 10, 10, 10));

        state.updateWeather(WeatherCondition.RAIN, 0, RaceEvent.NONE);
        state.grantTurn(0);
        assertFalse(state.moveOneTick(0));
        state.completeTurn(0);

        state.grantTurn(1);
        state.updateWeather(WeatherCondition.CLEAR, 1, RaceEvent.OBSTACLE);
        assertFalse(state.moveOneTick(1));
        state.completeTurn(1);

        state.grantTurn(2);
        state.updateWeather(WeatherCondition.CLEAR, 2, RaceEvent.BOOST);
        assertFalse(state.moveOneTick(2));
        state.completeTurn(2);

        assertEquals(8, state.carSnapshots().get(0).position());
        assertEquals(0, state.carSnapshots().get(1).position());
        assertEquals(20, state.carSnapshots().get(2).position());
    }

    @Test
    void separateWeatherThreadUpdatesStateAndStopsOnRaceShutdown() throws InterruptedException {
        RaceState state = new RaceState(weatherConfig(10_000, 1, 1, 1));
        WeatherThread weatherTask = new WeatherThread(state, 42, 10);
        Thread weatherThread = new Thread(weatherTask, "weather-test");
        long previousCount = state.weatherUpdateCount();
        weatherThread.start();

        try {
            assertTrue(state.awaitWeatherUpdate(previousCount, 2_000));
            assertTrue(state.weatherUpdateCount() > previousCount);
            assertNotNull(state.weatherCondition());
        } finally {
            state.stopRace();
            weatherThread.interrupt();
            weatherThread.join(TimeUnit.SECONDS.toMillis(2));
        }

        assertFalse(weatherThread.isAlive());
    }

    @Test
    void weatherThreadCannotBeConstructedWhenBonusIsDisabled() {
        RaceState state = new RaceState(new RaceConfig(3, 10, RaceConfig.TICK_MS, List.of(1, 1, 1)));

        assertThrows(IllegalArgumentException.class, () -> new WeatherThread(state));
    }

    @Test
    void rendererShowsWeatherWhenBonusIsEnabled() {
        RaceState state = new RaceState(weatherConfig(100, 1, 1, 1));
        state.updateWeather(WeatherCondition.FOG, 0, RaceEvent.NONE);
        state.grantTurn(0);
        state.moveOneTick(0);
        state.completeTurn(0);

        String rendered = new TrackRenderer().render(state, 1);

        assertTrue(rendered.contains("Weather: FOG"));
    }

    @Test
    void schedulerStartsAndJoinsWeatherThreadWhenEnabled() throws InterruptedException {
        RaceState state = new RaceState(weatherConfig(10_000, 1, 1, 1));
        RoundRobinScheduler scheduler = new RoundRobinScheduler(state, ignored -> { });
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread schedulerThread = new Thread(() -> {
            try {
                scheduler.run();
            } catch (Throwable throwable) {
                failure.set(throwable);
            }
        }, "weather-scheduler-test");
        schedulerThread.start();

        try {
            assertTrue(state.awaitWeatherUpdate(0, 2_000));
            scheduler.requestStop();
            schedulerThread.join(TimeUnit.SECONDS.toMillis(2));

            assertFalse(schedulerThread.isAlive());
            assertNull(failure.get());
            assertTrue(state.isRaceStopped());
            assertTrue(scheduler.allWorkersTerminated());
            assertTrue(scheduler.workerFailures().isEmpty());
        } finally {
            scheduler.requestStop();
            schedulerThread.interrupt();
            schedulerThread.join(TimeUnit.SECONDS.toMillis(2));
        }
    }

    private static RaceConfig weatherConfig(int distance, int... speeds) {
        return new RaceConfig(speeds.length, distance, RaceConfig.TICK_MS,
                List.of(speeds[0], speeds[1], speeds[2]), true, 42);
    }
}