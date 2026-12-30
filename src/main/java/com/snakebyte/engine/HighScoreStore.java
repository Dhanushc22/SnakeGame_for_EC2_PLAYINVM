package com.snakebyte.engine;

import com.snakebyte.model.Difficulty;
import com.snakebyte.model.GameMode;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Lightweight, dependency-free high score persistence in ~/.snakebyte/scores.properties.
 * Gracefully degrades to in-memory storage if the filesystem is read-only.
 */
public final class HighScoreStore {
    private final Path filePath;
    private final Properties props = new Properties();

    public HighScoreStore() {
        String home = System.getProperty("user.home", ".");
        this.filePath = Paths.get(home, ".snakebyte", "scores.properties");
        load();
    }

    public HighScoreStore(Path customPath) {
        this.filePath = customPath;
        load();
    }

    private static String key(GameMode mode, Difficulty difficulty) {
        return mode.name().toLowerCase() + "." + difficulty.name().toLowerCase();
    }

    public synchronized int getHighScore(GameMode mode, Difficulty difficulty) {
        String val = props.getProperty(key(mode, difficulty));
        if (val == null || val.isBlank()) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(val.trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * Records score if it beats the current record. Returns true if it is a new high score.
     */
    public synchronized boolean recordScore(GameMode mode, Difficulty difficulty, int score) {
        int current = getHighScore(mode, difficulty);
        if (score > current) {
            props.setProperty(key(mode, difficulty), Integer.toString(score));
            save();
            return true;
        }
        return false;
    }

    private void load() {
        if (filePath == null || !Files.exists(filePath)) {
            return;
        }
        try (InputStream in = Files.newInputStream(filePath)) {
            props.load(in);
        } catch (IOException ignored) {
        }
    }

    private void save() {
        if (filePath == null) {
            return;
        }
        try {
            Path parent = filePath.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }
            try (OutputStream out = Files.newOutputStream(filePath)) {
                props.store(out, "Snakebyte Terminal High Scores");
            }
        } catch (IOException ignored) {
        }
    }
}
