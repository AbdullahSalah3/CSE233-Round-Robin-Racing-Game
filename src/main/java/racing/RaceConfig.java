package racing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public record RaceConfig(int carCount, int finishLineDistance, int quantumMs, List<Integer> baseSpeeds) {
    public static final int TICK_MS = 100;
    public static final int DEFAULT_CAR_COUNT = 4;
    public static final int DEFAULT_FINISH_LINE_DISTANCE = 100;
    public static final int DEFAULT_QUANTUM_MS = 200;
    public static final int DEFAULT_BASE_SPEED = 5;

    public RaceConfig {
        if (carCount < 3) {
            throw new IllegalArgumentException("The race must have at least 3 cars.");
        }
        if (finishLineDistance <= 0) {
            throw new IllegalArgumentException("The finish-line distance must be positive.");
        }
        if (quantumMs <= 0 || quantumMs % TICK_MS != 0) {
            throw new IllegalArgumentException("The time quantum must be a positive multiple of " + TICK_MS + " ms.");
        }
        Objects.requireNonNull(baseSpeeds, "baseSpeeds");
        if (baseSpeeds.size() != carCount) {
            throw new IllegalArgumentException("Provide exactly one base speed for each car.");
        }
        for (Integer speed : baseSpeeds) {
            if (speed == null || speed <= 0) {
                throw new IllegalArgumentException("Every car's base speed must be positive.");
            }
        }
        baseSpeeds = List.copyOf(baseSpeeds);
    }

    public static RaceConfig defaults() {
        return new RaceConfig(
                DEFAULT_CAR_COUNT,
                DEFAULT_FINISH_LINE_DISTANCE,
                DEFAULT_QUANTUM_MS,
                Collections.nCopies(DEFAULT_CAR_COUNT, DEFAULT_BASE_SPEED)
        );
    }

    public static RaceConfig parse(String... args) {
        Objects.requireNonNull(args, "args");

        int carCount = DEFAULT_CAR_COUNT;
        int finishLineDistance = DEFAULT_FINISH_LINE_DISTANCE;
        int quantumMs = DEFAULT_QUANTUM_MS;
        List<Integer> requestedSpeeds = null;

        for (int index = 0; index < args.length; index++) {
            String argument = Objects.requireNonNull(args[index], "Argument must not be null.");
            int equalsIndex = argument.indexOf('=');
            String option = equalsIndex < 0 ? argument : argument.substring(0, equalsIndex);
            String value;
            if (equalsIndex >= 0) {
                value = argument.substring(equalsIndex + 1);
            } else {
                if (index + 1 >= args.length) {
                    throw new IllegalArgumentException("Missing value for " + option + ".");
                }
                value = args[++index];
            }

            switch (option) {
                case "--cars" -> carCount = parsePositiveInt(value, option);
                case "--distance" -> finishLineDistance = parsePositiveInt(value, option);
                case "--quantum-ms" -> quantumMs = parsePositiveInt(value, option);
                case "--speeds" -> requestedSpeeds = parseSpeeds(value);
                default -> throw new IllegalArgumentException("Unknown option: " + option);
            }
        }

        List<Integer> baseSpeeds = requestedSpeeds == null
                ? Collections.nCopies(carCount, DEFAULT_BASE_SPEED)
                : requestedSpeeds;
        return new RaceConfig(carCount, finishLineDistance, quantumMs, baseSpeeds);
    }

    public int ticksPerTurn() {
        return quantumMs / TICK_MS;
    }

    public String formatForConsole() {
        return String.format(
                Locale.ROOT,
                "Race configuration:%n  Cars: %d%n  Finish-line distance: %d units%n"
                        + "  Time quantum: %d ms of simulated running time (%d / %d = %d ticks per turn)%n"
                        + "  Base speeds: %s units per tick%n",
                carCount,
                finishLineDistance,
                quantumMs,
                quantumMs,
                TICK_MS,
                ticksPerTurn(),
                baseSpeeds
        );
    }

    private static List<Integer> parseSpeeds(String value) {
        String[] parts = value.split(",", -1);
        List<Integer> speeds = new ArrayList<>(parts.length);
        for (String part : parts) {
            speeds.add(parsePositiveInt(part.trim(), "--speeds"));
        }
        return speeds;
    }

    private static int parsePositiveInt(String value, String option) {
        try {
            int parsed = Integer.parseInt(value);
            if (parsed <= 0) {
                throw new IllegalArgumentException(option + " must be positive.");
            }
            return parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(option + " must be a positive integer.", exception);
        }
    }
}