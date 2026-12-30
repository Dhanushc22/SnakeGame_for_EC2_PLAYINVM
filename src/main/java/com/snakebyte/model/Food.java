package com.snakebyte.model;

/**
 * Active food item on the board.
 */
public record Food(Point position, FoodType type, int remainingTicks, int totalTicks) {
    public Food tick() {
        if (totalTicks <= 0) {
            return this;
        }
        return new Food(position, type, Math.max(0, remainingTicks - 1), totalTicks);
    }

    public boolean isExpired() {
        return totalTicks > 0 && remainingTicks <= 0;
    }

    public double lifetimeRatio() {
        if (totalTicks <= 0) {
            return 1.0;
        }
        return (double) remainingTicks / totalTicks;
    }
}
