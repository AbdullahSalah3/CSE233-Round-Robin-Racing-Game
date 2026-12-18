package racing.bonus;

import java.util.Objects;
import java.util.Random;

import racing.model.RaceEvent;
import racing.model.WeatherCondition;
import racing.state.RaceState;

public final class WeatherThread implements Runnable {
    public static final long DEFAULT_UPDATE_INTERVAL_MS = 250;

    private final RaceState raceState;
    private final Random random;
    private final long updateIntervalMs;

    public WeatherThread(RaceState raceState) {
        this(raceState, raceState.config().randomSeed(), DEFAULT_UPDATE_INTERVAL_MS);
    }

    public WeatherThread(RaceState raceState, long seed, long updateIntervalMs) {
        this.raceState = Objects.requireNonNull(raceState, "raceState");
        if (!raceState.config().weatherEnabled()) {
            throw new IllegalArgumentException("Weather bonus must be enabled in the race configuration.");
        }
        if (updateIntervalMs <= 0) {
            throw new IllegalArgumentException("Weather update interval must be positive.");
        }
        this.random = new Random(seed);
        this.updateIntervalMs = updateIntervalMs;
    }

    @Override
    public void run() {
        try {
            while (raceState.awaitWeatherInterval(updateIntervalMs)) {
                WeatherCondition[] weatherConditions = WeatherCondition.values();
                WeatherCondition nextWeather = weatherConditions[random.nextInt(weatherConditions.length)];
                RaceEvent event = chooseEvent();
                int targetCarIndex = random.nextInt(raceState.config().carCount());
                raceState.updateWeather(nextWeather, targetCarIndex, event);
            }
        } catch (InterruptedException exception) {
            raceState.stopRace();
            Thread.currentThread().interrupt();
        }
    }

    private RaceEvent chooseEvent() {
        return switch (random.nextInt(10)) {
            case 0 -> RaceEvent.OBSTACLE;
            case 1 -> RaceEvent.BOOST;
            default -> RaceEvent.NONE;
        };
    }
}