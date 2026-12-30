package com.snakebyte.model;

/**
 * Play modes determining arena rules.
 */
public enum GameMode {
    CLASSIC("Classic", "Walls are solid"),
    WRAP("Wrap", "Pass through edges"),
    OBSTACLES("Obstacles", "Navigate rock walls");

    private final String label;
    private final String description;

    GameMode(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }

    public GameMode next() {
        GameMode[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    public static GameMode fromName(String name) {
        if (name == null) {
            return CLASSIC;
        }
        for (GameMode m : values()) {
            if (m.name().equalsIgnoreCase(name.trim())) {
                return m;
            }
        }
        return CLASSIC;
    }
}
