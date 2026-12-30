package com.snakebyte;

import com.snakebyte.engine.HighScoreStore;
import com.snakebyte.engine.SnakeEngine;
import com.snakebyte.model.Difficulty;
import com.snakebyte.model.Direction;
import com.snakebyte.model.Food;
import com.snakebyte.model.FoodType;
import com.snakebyte.model.GameMode;
import com.snakebyte.model.GameSnapshot;
import com.snakebyte.model.GameState;
import com.snakebyte.model.Point;
import com.snakebyte.render.GameRenderer;
import com.snakebyte.terminal.InputDecoder;
import com.snakebyte.terminal.InputEvent;
import com.snakebyte.terminal.TerminalProfile;
import com.snakebyte.terminal.TerminalProfile.ColorSupport;
import com.snakebyte.terminal.TerminalProfile.OsType;
import com.snakebyte.terminal.Theme;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;

/**
 * Dependency-free test suite validating game logic, input decoding, and rendering modes.
 */
public final class SnakeEngineTest {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        run("movementAndInitialState", SnakeEngineTest::testMovementAndInitialState);
        run("noInstant180Reversal", SnakeEngineTest::testNoInstant180Reversal);
        run("bufferedRapidTurn", SnakeEngineTest::testBufferedRapidTurn);
        run("wallCollisionClassic", SnakeEngineTest::testWallCollisionClassic);
        run("wrapModeEdgePass", SnakeEngineTest::testWrapModeEdgePass);
        run("eatingFoodGrowsAndScores", SnakeEngineTest::testEatingFoodGrowsAndScores);
        run("goldenBonusFoodExpiry", SnakeEngineTest::testGoldenBonusFoodExpiry);
        run("obstaclesSafeSpawn", SnakeEngineTest::testObstaclesSafeSpawn);
        run("pauseAndResume", SnakeEngineTest::testPauseAndResume);
        run("inputDecoderArrowsAndKeys", SnakeEngineTest::testInputDecoderArrowsAndKeys);
        run("rendererUnicodeAndAscii", SnakeEngineTest::testRendererUnicodeAndAscii);
        run("highScorePersistence", SnakeEngineTest::testHighScorePersistence);

        System.out.println("\nResults: " + passed + " passed, " + failed + " failed.");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void run(String name, ThrowingRunnable test) {
        try {
            test.run();
            passed++;
            System.out.println("[PASS] " + name);
        } catch (Throwable t) {
            failed++;
            System.out.println("[FAIL] " + name + " -> " + t.getMessage());
        }
    }

    private static SnakeEngine newEngine(GameMode mode, Difficulty diff) {
        HighScoreStore store = new HighScoreStore(null);
        SnakeEngine engine = new SnakeEngine(store, new Random(42), 20, 14);
        engine.setMode(mode);
        engine.setDifficulty(diff);
        engine.startNewGame();
        return engine;
    }

    private static void testMovementAndInitialState() {
        SnakeEngine e = newEngine(GameMode.CLASSIC, Difficulty.NORMAL);
        GameSnapshot s0 = e.snapshot();
        assertEquals(GameState.PLAYING, s0.state(), "state");
        assertEquals(3, s0.snake().size(), "initial length");
        Point head0 = s0.snake().getFirst();
        e.tick();
        Point head1 = e.snapshot().snake().getFirst();
        assertEquals(head0.x() + 1, head1.x(), "moved right x");
        assertEquals(head0.y(), head1.y(), "moved right y");
    }

    private static void testNoInstant180Reversal() {
        SnakeEngine e = newEngine(GameMode.CLASSIC, Difficulty.NORMAL);
        Point head0 = e.snapshot().snake().getFirst();
        e.queueDirection(Direction.LEFT); // opposite of initial RIGHT
        e.tick();
        Point head1 = e.snapshot().snake().getFirst();
        assertEquals(head0.x() + 1, head1.x(), "should ignore opposite direction");
        assertEquals(GameState.PLAYING, e.state(), "still playing");
    }

    private static void testBufferedRapidTurn() {
        SnakeEngine e = newEngine(GameMode.CLASSIC, Difficulty.NORMAL);
        Point head0 = e.snapshot().snake().getFirst();
        e.queueDirection(Direction.UP);
        e.queueDirection(Direction.LEFT);
        e.tick();
        Point head1 = e.snapshot().snake().getFirst();
        assertEquals(head0.y() - 1, head1.y(), "first tick moves UP");
        e.tick();
        Point head2 = e.snapshot().snake().getFirst();
        assertEquals(head1.x() - 1, head2.x(), "second tick moves LEFT");
    }

    private static void testWallCollisionClassic() {
        SnakeEngine e = newEngine(GameMode.CLASSIC, Difficulty.NORMAL);
        for (int i = 0; i < 30 && e.state() == GameState.PLAYING; i++) {
            e.tick();
        }
        assertEquals(GameState.GAME_OVER, e.state(), "hit wall -> game over");
    }

    private static void testWrapModeEdgePass() {
        SnakeEngine e = newEngine(GameMode.WRAP, Difficulty.NORMAL);
        for (int i = 0; i < 25; i++) {
            e.tick();
        }
        assertEquals(GameState.PLAYING, e.state(), "wrap mode stays alive across edges");
    }

    private static void testEatingFoodGrowsAndScores() {
        SnakeEngine e = newEngine(GameMode.CLASSIC, Difficulty.NORMAL);
        Point head = e.snapshot().snake().getFirst();
        Point foodPos = new Point(head.x() + 1, head.y());
        e.setRegularFoodForTest(new Food(foodPos, FoodType.REGULAR, 0, 0));
        e.tick();
        GameSnapshot snap = e.snapshot();
        assertTrue(snap.score() > 0, "score should increase");
        assertEquals(4, snap.snake().size(), "snake should grow from 3 to 4");
        assertEquals(1, snap.foodEaten(), "foodEaten count");
    }

    private static void testGoldenBonusFoodExpiry() {
        SnakeEngine e = newEngine(GameMode.CLASSIC, Difficulty.NORMAL);
        e.setBonusFoodForTest(new Food(new Point(0, 0), FoodType.GOLDEN, 2, 2));
        e.tick();
        assertTrue(e.snapshot().bonusFood() != null, "bonus still present after 1 tick");
        e.tick();
        assertTrue(e.snapshot().bonusFood() == null, "bonus expired after 2 ticks");
    }

    private static void testObstaclesSafeSpawn() {
        SnakeEngine e = newEngine(GameMode.OBSTACLES, Difficulty.HARD);
        GameSnapshot snap = e.snapshot();
        assertTrue(!snap.obstacles().isEmpty(), "obstacles generated");
        for (Point seg : snap.snake()) {
            assertTrue(!snap.obstacles().contains(seg), "obstacle must not overlap snake spawn");
        }
        // First 3 forward ticks must be safe
        e.tick();
        e.tick();
        e.tick();
        assertEquals(GameState.PLAYING, e.state(), "snake runway must be clear");
    }

    private static void testPauseAndResume() {
        SnakeEngine e = newEngine(GameMode.CLASSIC, Difficulty.NORMAL);
        Point before = e.snapshot().snake().getFirst();
        e.togglePause();
        assertEquals(GameState.PAUSED, e.state(), "paused");
        e.tick();
        assertEquals(before, e.snapshot().snake().getFirst(), "frozen while paused");
        e.togglePause();
        assertEquals(GameState.PLAYING, e.state(), "resumed");
        e.tick();
        assertEquals(before.x() + 1, e.snapshot().snake().getFirst().x(), "moves after resume");
    }

    private static void testInputDecoderArrowsAndKeys() {
        InputDecoder decoder = new InputDecoder();
        byte[] seq = "\033[A\033[B\033[C\033[D\033OAwspqr".getBytes(StandardCharsets.UTF_8);
        List<InputEvent> events = decoder.feed(seq, seq.length);
        assertEquals(List.of(
                InputEvent.UP,
                InputEvent.DOWN,
                InputEvent.RIGHT,
                InputEvent.LEFT,
                InputEvent.UP,
                InputEvent.UP,
                InputEvent.DOWN,
                InputEvent.PAUSE,
                InputEvent.QUIT,
                InputEvent.RESTART
        ), events, "decoded events");
    }

    private static void testRendererUnicodeAndAscii() {
        SnakeEngine e = newEngine(GameMode.CLASSIC, Difficulty.NORMAL);
        GameRenderer renderer = new GameRenderer();

        TerminalProfile uni = new TerminalProfile(OsType.MAC, ColorSupport.TRUE_COLOR, true, true, "xterm-256color");
        String uniFrame = renderer.render(e.snapshot(), uni, Theme.BLACK, 80, 26, 0);
        assertTrue(uniFrame.contains("██") && uniFrame.contains("SCORE"), "unicode borderless frame");
        assertTrue(!uniFrame.contains("╭"), "playfield should have no outline");

        TerminalProfile ascii = new TerminalProfile(OsType.LINUX, ColorSupport.NONE, false, false, "dumb");
        String asciiFrame = renderer.render(e.snapshot(), ascii, Theme.BLACK, 80, 26, 0);
        assertTrue(asciiFrame.contains("OO") && asciiFrame.contains("SCORE"), "ascii borderless frame");
        assertTrue(!asciiFrame.contains("\033["), "no ANSI escapes in dumb/no-color mode");
    }

    private static void testHighScorePersistence() throws Exception {
        Path tmp = Files.createTempFile("snakebyte-scores-", ".properties");
        try {
            HighScoreStore s1 = new HighScoreStore(tmp);
            assertTrue(s1.recordScore(GameMode.CLASSIC, Difficulty.HARD, 120), "first record");
            assertTrue(!s1.recordScore(GameMode.CLASSIC, Difficulty.HARD, 80), "lower score ignored");

            HighScoreStore s2 = new HighScoreStore(tmp);
            assertEquals(120, s2.getHighScore(GameMode.CLASSIC, Difficulty.HARD), "persisted high score");
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static void assertEquals(Object expected, Object actual, String label) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(label + ": expected <" + expected + "> but got <" + actual + ">");
        }
    }

    private static void assertTrue(boolean cond, String label) {
        if (!cond) {
            throw new AssertionError(label + ": expected true");
        }
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }
}
