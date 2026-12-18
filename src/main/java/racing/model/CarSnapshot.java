package racing.model;

public record CarSnapshot(
        int id,
        String name,
        int baseSpeed,
        long position,
        CarStatus status,
        int finishingRank
) {
}