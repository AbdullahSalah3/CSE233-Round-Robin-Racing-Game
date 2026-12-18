package racing.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import racing.config.RaceConfig;
import racing.model.RaceResult;
import racing.scheduler.RoundRobinScheduler;
import racing.state.RaceState;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RaceResultTest {
    @Test
    void announcesFirstFinisherAndPrintsCompleteResults() throws InterruptedException {
        RaceState state = new RaceState(new RaceConfig(3, 20, RaceConfig.TICK_MS, List.of(20, 10, 10)));
        List<String> output = new ArrayList<>();
        RoundRobinScheduler scheduler = new RoundRobinScheduler(state, output::add);

        scheduler.run();

        List<String> winnerAnnouncements = output.stream()
                .filter(line -> line.startsWith("Winner:"))
                .toList();
        assertEquals(1, winnerAnnouncements.size());
        assertTrue(winnerAnnouncements.get(0).contains("Winner: Car 1 (#1)"));

        String finalOutput = output.get(output.size() - 1);
        assertTrue(finalOutput.contains("Finishing order:"));
        assertTrue(finalOutput.contains("1. Car 1 (#1) - 20 units"));
        assertTrue(finalOutput.contains("2. Car 2 (#2) - 20 units"));
        assertTrue(finalOutput.contains("Final positions:"));
        assertTrue(finalOutput.contains("Car 3 (#3): 20 units (FINISHED)"));
        assertTrue(state.isRaceFinished());
    }

    @Test
    void reportsNoWinnerWhenNoCarHasFinished() {
        RaceState state = new RaceState(new RaceConfig(3, 100, RaceConfig.TICK_MS, List.of(1, 2, 3)));
        RaceResult result = RaceResult.from(
                state.carSnapshots(), state.isRaceFinished(), state.isRaceStopped()
        );

        assertFalse(result.winner().isPresent());
        assertTrue(result.formatFinalResults().contains("No cars finished."));
    }
}