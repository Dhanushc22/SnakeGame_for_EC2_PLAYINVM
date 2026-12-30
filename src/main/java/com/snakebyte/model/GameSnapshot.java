package com.snakebyte.model;

import java.util.List;
import java.util.Set;

/**
 * Immutable snapshot of the game state handed to the renderer each frame.
 */
public record GameSnapshot(
        GameState state,
        GameMode mode,
        Difficulty difficulty,
        int width,
        int height,
        List<Point> snake,
        Direction headDirection,
        Food regularFood,
        Food bonusFood,
        Set<Point> obstacles,
        int score,
        int highScore,
        boolean newHighScore,
        int level,
        int foodEaten,
        int comboCount,
        int comboTicksLeft,
        int speedEffectTicksLeft,
        String speedEffectLabel,
        long currentTickMs,
        String statusMessage,
        String gameOverReason,
        long elapsedSeconds
) {
}
