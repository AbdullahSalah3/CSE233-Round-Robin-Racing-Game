package racing.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import racing.config.RaceConfig;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RaceConfigTest {
    @Test
    void defaultsToFourCarsAndDeterministicSpeeds() {
        RaceConfig config = RaceConfig.parse();

        assertEquals(4, config.carCount());
        assertEquals(100, config.finishLineDistance());
        assertEquals(200, config.quantumMs());
        assertEquals(List.of(5, 5, 5, 5), config.baseSpeeds());
        assertEquals(2, config.ticksPerTurn());
        assertFalse(config.weatherEnabled());
        assertEquals(RaceConfig.DEFAULT_RANDOM_SEED, config.randomSeed());
    }

    @Test
    void parsesSeparatedAndEqualsStyleOptions() {
        RaceConfig config = RaceConfig.parse(
                "--cars", "3",
                "--distance=80",
                "--quantum-ms", "300",
                "--speeds=2,4,6"
        );

        assertEquals(3, config.carCount());
        assertEquals(80, config.finishLineDistance());
        assertEquals(300, config.quantumMs());
        assertEquals(3, config.ticksPerTurn());
        assertEquals(List.of(2, 4, 6), config.baseSpeeds());
        assertTrue(config.formatForConsole().contains("300 / 100 = 3 ticks per turn"));
    }

    @Test
    void enablesWeatherOnlyWhenRequestedAndAcceptsFixedSeed() {
        RaceConfig config = RaceConfig.parse("--weather", "--seed", "-17");

        assertTrue(config.weatherEnabled());
        assertEquals(-17L, config.randomSeed());
        assertTrue(config.formatForConsole().contains("Weather bonus: enabled (seed -17)"));
    }

    @Test
    void rejectsFewerThanThreeCars() {
        assertThrows(IllegalArgumentException.class, () -> RaceConfig.parse("--cars", "2"));
    }

    @Test
    void rejectsNonPositiveDistanceAndSpeed() {
        assertThrows(IllegalArgumentException.class, () -> RaceConfig.parse("--distance", "0"));
        assertThrows(IllegalArgumentException.class, () -> RaceConfig.parse("--speeds", "1,0,3"));
    }

    @Test
    void rejectsQuantumThatCannotBeConvertedToWholeTicks() {
        assertThrows(IllegalArgumentException.class, () -> RaceConfig.parse("--quantum-ms", "150"));
    }

    @Test
    void rejectsMismatchedSpeedCountAndInvalidOptions() {
        assertThrows(IllegalArgumentException.class, () -> RaceConfig.parse("--cars", "3", "--speeds", "1,2"));
        assertThrows(IllegalArgumentException.class, () -> RaceConfig.parse("--unknown", "1"));
        assertThrows(IllegalArgumentException.class, () -> RaceConfig.parse("--cars"));
    }
}