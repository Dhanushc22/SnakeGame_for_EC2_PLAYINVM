package com.snakebyte.model;

/**
 * Immutable 2D coordinate on the game grid.
 */
public record Point(int x, int y) {
    public Point translate(Direction dir) {
        return new Point(x + dir.dx(), y + dir.dy());
    }
}
