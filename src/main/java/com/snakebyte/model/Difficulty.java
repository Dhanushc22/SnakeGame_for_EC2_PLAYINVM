package com.snakebyte.model;

/**
 * Difficulty presets controlling speed curve, scoring, and obstacle density.
 */
public enum Difficulty {
    EASY("Easy", 150, 75, 1.0, 0.025),
    NORMAL("Normal", 115, 58, 1.5, 0.04),
    HARD("Hard", 85, 44, 2.0, 0.06),
    INSANE("Insane", 62, 34, 3.0, 0.085);

    private final String label;
    private final long baseTickMs;
    private final long minTickMs;
    private final double scoreMultiplier;
    private final double obstacleRatio;

    Difficulty(String label, long baseTickMs, long minTickMs, double scoreMultiplier, double obstacleRatio) {
        this.label = label;
        this.baseTickMs = baseTickMs;
        this.minTickMs = minTickMs;
        this.scoreMultiplier = scoreMultiplier;
        this.obstacleRatio = obstacleRatio;
    }

    public String label() {
        return label;
    }

    public long baseTickMs() {
        return baseTickMs;
    }

    public long minTickMs() {
        return minTickMs;
    }

    public double scoreMultiplier() {
        return scoreMultiplier;
    }

    public double obstacleRatio() {
        return obstacleRatio;
    }

    public Difficulty next() {
        Difficulty[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    public static Difficulty fromName(String name) {
        if (name == null) {
            return NORMAL;
        }
        for (Difficulty d : values()) {
            if (d.name().equalsIgnoreCase(name.trim())) {
                return d;
            }
        }
        return NORMAL;
    }
}
