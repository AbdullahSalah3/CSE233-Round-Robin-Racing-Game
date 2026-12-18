package racing.model;

public enum WeatherCondition {
    CLEAR(1.0),
    RAIN(0.75),
    FOG(0.5);

    private final double speedMultiplier;

    WeatherCondition(double speedMultiplier) {
        this.speedMultiplier = speedMultiplier;
    }

    public long adjustSpeed(int baseSpeed) {
        return Math.max(1, Math.round(baseSpeed * speedMultiplier));
    }
}