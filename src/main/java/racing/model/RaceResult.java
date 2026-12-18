package racing.model;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record RaceResult(
        List<CarSnapshot> finishingOrder,
        List<CarSnapshot> finalPositions,
        boolean raceFinished,
        boolean raceStopped
) {
    public RaceResult {
        finishingOrder = List.copyOf(Objects.requireNonNull(finishingOrder, "finishingOrder"));
        finalPositions = List.copyOf(Objects.requireNonNull(finalPositions, "finalPositions"));
    }

    public static RaceResult from(List<CarSnapshot> cars, boolean raceFinished, boolean raceStopped) {
        Objects.requireNonNull(cars, "cars");
        List<CarSnapshot> finishedCars = cars.stream()
                .filter(car -> car.finishingRank() > 0)
                .sorted(Comparator.comparingInt(CarSnapshot::finishingRank))
                .toList();
        return new RaceResult(finishedCars, cars, raceFinished, raceStopped);
    }

    public Optional<CarSnapshot> winner() {
        return finishingOrder.isEmpty() ? Optional.empty() : Optional.of(finishingOrder.get(0));
    }

    public String formatWinnerAnnouncement() {
        return winner()
                .map(car -> String.format(
                        "Winner: %s (#%d) crossed at %d units.", car.name(), car.id(), car.position()
                ))
                .orElse("");
    }

    public String formatFinalResults() {
        StringBuilder output = new StringBuilder("Final race results:");
        if (raceStopped) {
            output.append(System.lineSeparator()).append("Race stopped before every car finished.");
        } else if (raceFinished) {
            output.append(System.lineSeparator()).append("Race completed.");
        }

        output.append(System.lineSeparator()).append("Finishing order:");
        if (finishingOrder.isEmpty()) {
            output.append(System.lineSeparator()).append("  No cars finished.");
        } else {
            for (CarSnapshot car : finishingOrder) {
                output.append(System.lineSeparator()).append(String.format(
                        "%d. %s (#%d) - %d units",
                        car.finishingRank(), car.name(), car.id(), car.position()
                ));
            }
        }

        output.append(System.lineSeparator()).append("Final positions:");
        for (CarSnapshot car : finalPositions) {
            output.append(System.lineSeparator()).append(String.format(
                    "  %s (#%d): %d units (%s)", car.name(), car.id(), car.position(), car.status()
            ));
        }
        return output.toString();
    }
}