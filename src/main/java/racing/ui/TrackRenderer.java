package racing.ui;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import racing.model.CarSnapshot;
import racing.model.CarStatus;
import racing.state.RaceState;

public final class TrackRenderer {
    private static final int TRACK_WIDTH = 30;

    public String render(RaceState raceState, int lastRunningCarId) {
        Objects.requireNonNull(raceState, "raceState");
        int finishLineDistance = raceState.config().finishLineDistance();
        List<CarSnapshot> cars = raceState.carSnapshots();
        StringBuilder output = new StringBuilder(String.format(
                Locale.ROOT,
                "Cycle %d, turn %d - Car %d ran",
                raceState.cycleNumber(),
                raceState.turnNumber(),
                lastRunningCarId
        ));
        if (raceState.config().weatherEnabled()) {
            output.append(" | Weather: ").append(raceState.lastTurnWeatherCondition());
        }

        for (CarSnapshot car : cars) {
            double progress = Math.min(1.0, (double) car.position() / finishLineDistance);
            int markerPosition = (int) (progress * (TRACK_WIDTH - 1));
            char marker = car.status() == CarStatus.FINISHED ? 'F' : '>';
            CarStatus displayedStatus = car.status();
            if (car.id() == lastRunningCarId
                    && displayedStatus != CarStatus.FINISHED
                    && displayedStatus != CarStatus.BLOCKED) {
                displayedStatus = CarStatus.RUNNING;
            }
            String track = "-".repeat(markerPosition)
                    + marker
                    + " ".repeat(TRACK_WIDTH - markerPosition - 1);
            output.append(System.lineSeparator()).append(String.format(
                    Locale.ROOT,
                    "[%s |%s| %d/%d %s]",
                    car.name(),
                    track,
                    car.position(),
                    finishLineDistance,
                    displayedStatus
            ));
        }
        return output.toString();
    }
}