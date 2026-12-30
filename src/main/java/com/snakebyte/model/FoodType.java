package com.snakebyte.model;

/**
 * Types of food/pickups that can spawn in the arena.
 */
public enum FoodType {
    REGULAR("Apple", 10, 1, 0, false),
    GOLDEN("Golden", 35, 2, 55, true),
    SLOW("Calm", 15, 1, 45, true),
    TURBO("Surge", 25, 1, 40, true);

    private final String label;
    private final int points;
    private final int growth;
    private final int lifetimeTicks; // 0 means permanent
    private final boolean bonus;

    FoodType(String label, int points, int growth, int lifetimeTicks, boolean bonus) {
        this.label = label;
        this.points = points;
        this.growth = growth;
        this.lifetimeTicks = lifetimeTicks;
        this.bonus = bonus;
    }

    public String label() {
        return label;
    }

    public int points() {
        return points;
    }

    public int growth() {
        return growth;
    }

    public int lifetimeTicks() {
        return lifetimeTicks;
    }

    public boolean isBonus() {
        return bonus;
    }
}
