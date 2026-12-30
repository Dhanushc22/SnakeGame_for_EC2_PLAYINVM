package com.snakebyte;

import com.snakebyte.engine.HighScoreStore;
import com.snakebyte.engine.SnakeEngine;
import com.snakebyte.model.Difficulty;
import com.snakebyte.model.Direction;
import com.snakebyte.model.GameMode;
import com.snakebyte.model.GameState;
import com.snakebyte.render.GameRenderer;
import com.snakebyte.terminal.InputEvent;
import com.snakebyte.terminal.TerminalController;
import com.snakebyte.terminal.TerminalProfile;
import com.snakebyte.terminal.Theme;

import java.util.List;

/**
 * Entry point for Snakebyte Terminal.
 * Parses CLI flags, sets up cross-terminal I/O, and runs the fixed-timestep game loop.
 */
public final class Main {
    private static final long INPUT_POLL_SLEEP_MS = 16L; // ~60 Hz input responsiveness
    private static final long RESIZE_CHECK_INTERVAL_MS = 1500L;

    public static void main(String[] args) {
        Config config = parseArgs(args);
        if (config.showHelp) {
            printHelp();
            return;
        }

        TerminalProfile profile = TerminalProfile.detect(config.forceAscii, config.forceNoColor);
        if (config.checkOnly) {
            int[] sz = profile.querySize();
            System.out.println("Snakebyte Terminal Diagnostics");
            System.out.println("  " + profile.describe());
            System.out.println("  size=" + sz[0] + "x" + sz[1]);
            System.out.println("  theme=" + config.theme.label());
            return;
        }

        int[] initialSize = profile.querySize();
        int boardW = config.customWidth > 0 ? config.customWidth : computeBoardWidth(initialSize[0]);
        int boardH = config.customHeight > 0 ? config.customHeight : computeBoardHeight(initialSize[1]);

        HighScoreStore scoreStore = new HighScoreStore();
        SnakeEngine engine = new SnakeEngine(scoreStore);
        engine.setMode(config.mode);
        engine.setDifficulty(config.difficulty);
        engine.resizeBoard(boardW, boardH);

        GameRenderer renderer = new GameRenderer();
        Theme theme = config.theme;

        int termCols = initialSize[0];
        int termRows = initialSize[1];
        long lastResizeCheck = System.currentTimeMillis();
        long lastTickTime = System.currentTimeMillis();
        long frameCount = 0;
        boolean dirty = true;
        String lastFrame = "";

        try (TerminalController terminal = new TerminalController(profile)) {
            terminal.enter();

            boolean running = true;
            while (running) {
                long now = System.currentTimeMillis();

                // Check terminal resize only when not spamming frames (avoid subprocess jitter during play)
                if (now - lastResizeCheck >= RESIZE_CHECK_INTERVAL_MS
                        && engine.state() != GameState.PLAYING) {
                    lastResizeCheck = now;
                    int[] sz = profile.querySize();
                    if (sz[0] != termCols || sz[1] != termRows) {
                        termCols = sz[0];
                        termRows = sz[1];
                        if (config.customWidth <= 0 && config.customHeight <= 0) {
                            engine.resizeBoard(computeBoardWidth(termCols), computeBoardHeight(termRows));
                        }
                        terminal.clearScreen();
                        dirty = true;
                    }
                }

                // Process keyboard input
                List<InputEvent> events = terminal.pollInput();
                for (InputEvent ev : events) {
                    dirty = true;
                    switch (ev) {
                        case UP -> engine.queueDirection(Direction.UP);
                        case DOWN -> engine.queueDirection(Direction.DOWN);
                        case LEFT -> engine.queueDirection(Direction.LEFT);
                        case RIGHT -> engine.queueDirection(Direction.RIGHT);
                        case CONFIRM -> {
                            if (engine.state() == GameState.MENU || engine.state() == GameState.GAME_OVER) {
                                engine.startNewGame();
                                lastTickTime = System.currentTimeMillis();
                            } else if (engine.state() == GameState.PAUSED) {
                                engine.togglePause();
                                lastTickTime = System.currentTimeMillis();
                            }
                        }
                        case PAUSE -> {
                            if (engine.state() == GameState.MENU) {
                                engine.startNewGame();
                                lastTickTime = System.currentTimeMillis();
                            } else if (engine.state() == GameState.PLAYING || engine.state() == GameState.PAUSED) {
                                engine.togglePause();
                                lastTickTime = System.currentTimeMillis();
                            } else if (engine.state() == GameState.GAME_OVER) {
                                engine.startNewGame();
                                lastTickTime = System.currentTimeMillis();
                            }
                        }
                        case RESTART -> {
                            engine.startNewGame();
                            lastTickTime = System.currentTimeMillis();
                        }
                        case CYCLE_MODE -> {
                            if (engine.state() == GameState.MENU) {
                                engine.cycleMode();
                            } else {
                                engine.returnToMenu();
                            }
                        }
                        case CYCLE_DIFFICULTY -> {
                            if (engine.state() == GameState.MENU) {
                                engine.cycleDifficulty();
                            }
                        }
                        case CYCLE_THEME -> theme = theme.next();
                        case TOGGLE_GLYPHS -> profile = profile.withUnicode(!profile.unicodeSupported());
                        case SELECT_EASY -> {
                            if (engine.state() == GameState.MENU) engine.setDifficulty(Difficulty.EASY);
                        }
                        case SELECT_NORMAL -> {
                            if (engine.state() == GameState.MENU) engine.setDifficulty(Difficulty.NORMAL);
                        }
                        case SELECT_HARD -> {
                            if (engine.state() == GameState.MENU) engine.setDifficulty(Difficulty.HARD);
                        }
                        case SELECT_INSANE -> {
                            if (engine.state() == GameState.MENU) engine.setDifficulty(Difficulty.INSANE);
                        }
                        case QUIT -> running = false;
                    }
                    if (!running) {
                        break;
                    }
                }

                // Fixed-timestep game tick
                if (engine.state() == GameState.PLAYING) {
                    long tickMs = engine.currentTickMs();
                    if (now - lastTickTime >= tickMs) {
                        engine.tick();
                        lastTickTime = now;
                        dirty = true;
                    }
                } else if (engine.state() == GameState.MENU && (frameCount % 6 == 0)) {
                    dirty = true;
                }

                // Render only when content actually changed (eliminates flicker/vibration)
                if (dirty) {
                    String frame = renderer.render(engine.snapshot(), profile, theme, termCols, termRows, frameCount);
                    if (!frame.equals(lastFrame)) {
                        terminal.renderFrame(frame);
                        lastFrame = frame;
                    }
                    dirty = false;
                }
                frameCount++;

                try {
                    Thread.sleep(INPUT_POLL_SLEEP_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    private static int computeBoardWidth(int termCols) {
        // Compact comfortable frame size, never sprawling across huge terminals
        int fit = Math.max(SnakeEngine.MIN_WIDTH, (termCols - 6) / 2);
        return Math.min(28, fit);
    }

    private static int computeBoardHeight(int termRows) {
        // Compact comfortable height
        int fit = Math.max(SnakeEngine.MIN_HEIGHT, termRows - 8);
        return Math.min(16, fit);
    }

    private static Config parseArgs(String[] args) {
        Config cfg = new Config();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "-h", "--help" -> cfg.showHelp = true;
                case "--ascii" -> cfg.forceAscii = true;
                case "--no-color" -> cfg.forceNoColor = true;
                case "--check" -> cfg.checkOnly = true;
                case "--theme" -> {
                    if (i + 1 < args.length) cfg.theme = Theme.fromName(args[++i]);
                }
                case "--mode" -> {
                    if (i + 1 < args.length) cfg.mode = GameMode.fromName(args[++i]);
                }
                case "--difficulty" -> {
                    if (i + 1 < args.length) cfg.difficulty = Difficulty.fromName(args[++i]);
                }
                case "--size" -> {
                    if (i + 1 < args.length) {
                        String[] parts = args[++i].toLowerCase().split("x");
                        if (parts.length == 2) {
                            try {
                                cfg.customWidth = Integer.parseInt(parts[0].trim());
                                cfg.customHeight = Integer.parseInt(parts[1].trim());
                            } catch (NumberFormatException ignored) {
                            }
                        }
                    }
                }
                default -> {
                    // Ignore unknown flags gracefully
                }
            }
        }
        return cfg;
    }

    private static void printHelp() {
        System.out.println("""
                Snakebyte Terminal - Professional Java Terminal Snake

                Usage:
                  java -jar snakebyte.jar [options]

                Options:
                  --mode <classic|wrap|obstacles>       Starting game mode (default: wrap)
                  --difficulty <easy|normal|hard|insane> Starting difficulty (default: normal)
                  --theme <black|emerald|cyberpunk|amber|mono> Color theme (default: black)
                  --size <WxH>                          Fixed board size, e.g. 28x18
                  --ascii                               Force pure ASCII glyphs (no Unicode)
                  --no-color                            Disable ANSI colors (respects NO_COLOR)
                  --check                               Print detected terminal capabilities and exit
                  -h, --help                            Show this help message

                Controls:
                  Move:       Arrow Keys / WASD / HJKL (Vim)
                  Start:      Enter / Space
                  Pause:      P / Space / Esc
                  Restart:    R
                  Mode:       M (cycles mode on menu, returns to menu in-game)
                  Difficulty: F or 1-4 (on menu)
                  Theme:      T
                  Glyphs:     G (toggle Unicode / ASCII)
                  Quit:       Q / Ctrl+C
                """);
    }

    private static final class Config {
        boolean showHelp;
        boolean forceAscii;
        boolean forceNoColor;
        boolean checkOnly;
        Theme theme = Theme.BLACK;
        GameMode mode = GameMode.WRAP;
        Difficulty difficulty = Difficulty.NORMAL;
        int customWidth = -1;
        int customHeight = -1;
    }
}
