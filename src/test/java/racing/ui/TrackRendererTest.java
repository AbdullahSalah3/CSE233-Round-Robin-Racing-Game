package racing.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import racing.config.RaceConfig;
import racing.model.RaceEvent;
import racing.model.WeatherCondition;
import racing.state.RaceState;
import racing.ui.TrackRenderer;

import static org.junit.jupiter.api.Assertions.assertTrue;

class TrackRendererTest {
    @Test
    void rendersCycleTurnCarPositionAndEveryTrack() {
        RaceState state = new RaceState(config(20, 5, 2, 3));
        state.advanceCycle();
        state.grantTurn(0);
        state.moveOneTick(0);
        state.completeTurn(0);

        String rendered = new TrackRenderer().render(state, 1);

        assertTrue(rendered.contains("Cycle 1, turn 1 - Car 1 ran"));
        assertTrue(rendered.contains("[Car 1 |"));
        assertTrue(rendered.contains("5/20 RUNNING"));
        assertTrue(rendered.contains("0/20 WAITING"));
        assertTrue(rendered.contains("Car 2"));
        assertTrue(rendered.contains("Car 3"));
    }

    @Test
    void rendersWeatherCapturedAtTurnStartAndAppliedDuringTurn() {
        RaceState state = weatherConfig(100, 10, 10, 10);
        state.updateWeather(WeatherCondition.RAIN, 0, RaceEvent.NONE);
        state.grantTurn(0);
        state.updateWeather(WeatherCondition.FOG, 0, RaceEvent.NONE);
        state.moveOneTick(0);
        state.completeTurn(0);

        String rendered = new TrackRenderer().render(state, 1);

        assertTrue(rendered.contains("Weather: RAIN"));
        assertTrue(rendered.contains("8/100 RUNNING"));
    }

    @Test
    void marksFinishedCarAtFinishLineAndShowsActualPosition() {
        RaceState state = new RaceState(config(10, 20, 1, 1));
        state.grantTurn(0);
        state.moveOneTick(0);
        state.completeTurn(0);

        String rendered = new TrackRenderer().render(state, 1);

        assertTrue(rendered.contains("F| 20/10 FINISHED"));
    }

    private static RaceConfig config(int distance, int... speeds) {
        return new RaceConfig(speeds.length, distance, RaceConfig.TICK_MS, List.of(speeds[0], speeds[1], speeds[2]));
    }

    private static RaceState weatherConfig(int distance, int... speeds) {
        return new RaceState(new RaceConfig(
                speeds.length, distance, RaceConfig.TICK_MS,
                List.of(speeds[0], speeds[1], speeds[2]), true, 42
        ));
    }
}