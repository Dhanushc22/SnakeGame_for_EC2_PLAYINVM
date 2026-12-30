package com.snakebyte.engine;

import com.snakebyte.model.Difficulty;
import com.snakebyte.model.Direction;
import com.snakebyte.model.Food;
import com.snakebyte.model.FoodType;
import com.snakebyte.model.GameMode;
import com.snakebyte.model.GameSnapshot;
import com.snakebyte.model.GameState;
import com.snakebyte.model.Point;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Pure, deterministic game engine for Snakebyte Terminal.
 * Decoupled from terminal I/O so every rule can be cleanly unit-tested.
 */
public final class SnakeEngine {
    public static final int DEFAULT_WIDTH = 28;
    public static final int DEFAULT_HEIGHT = 18;
    public static final int MIN_WIDTH = 16;
    public static final int MIN_HEIGHT = 12;
    public static final int MAX_WIDTH = 44;
    public static final int MAX_HEIGHT = 26;

    private static final int MAX_QUEUED_DIRS = 3;
    private static final int COMBO_WINDOW_TICKS = 26;
    private static final int MAX_COMBO = 5;

    private final HighScoreStore highScoreStore;
    private final Random random;

    private int width;
    private int height;
    private GameState state = GameState.MENU;
    private GameMode mode = GameMode.CLASSIC;
    private Difficulty difficulty = Difficulty.NORMAL;

    private final Deque<Point> snake = new ArrayDeque<>();
    private final Deque<Direction> directionQueue = new ArrayDeque<>();
    private Direction currentDirection = Direction.RIGHT;
    private int pendingGrowth;

    private final Set<Point> obstacles = new LinkedHashSet<>();
    private Food regularFood;
    private Food bonusFood;

    private int score;
    private boolean newHighScore;
    private int level = 1;
    private int foodEaten;
    private int comboCount;
    private int comboTicksLeft;

    private int speedEffectTicksLeft;
    private double speedEffectFactor = 1.0; // >1.0 slower, <1.0 faster
    private String speedEffectLabel;

    private String statusMessage = "";
    private int statusTicksLeft;
    private String gameOverReason;
    private long playStartedMs;
    private long pausedAtMs;
    private long totalPausedMs;

    public SnakeEngine(HighScoreStore highScoreStore, Random random, int width, int height) {
        this.highScoreStore = highScoreStore;
        this.random = random;
        this.width = clamp(width, MIN_WIDTH, MAX_WIDTH);
        this.height = clamp(height, MIN_HEIGHT, MAX_HEIGHT);
        resetArena(false);
    }

    public SnakeEngine(HighScoreStore highScoreStore) {
        this(highScoreStore, new Random(), DEFAULT_WIDTH, DEFAULT_HEIGHT);
    }

    public void setMode(GameMode mode) {
        if (mode != null) {
            this.mode = mode;
        }
    }

    public void cycleMode() {
        this.mode = this.mode.next();
    }

    public void setDifficulty(Difficulty difficulty) {
        if (difficulty != null) {
            this.difficulty = difficulty;
        }
    }

    public void cycleDifficulty() {
        this.difficulty = this.difficulty.next();
    }

    public void resizeBoard(int newWidth, int newHeight) {
        int clampedW = clamp(newWidth, MIN_WIDTH, MAX_WIDTH);
        int clampedH = clamp(newHeight, MIN_HEIGHT, MAX_HEIGHT);
        if (clampedW == this.width && clampedH == this.height) {
            return;
        }
        this.width = clampedW;
        this.height = clampedH;
        if (state == GameState.MENU) {
            resetArena(false);
        }
    }

    public void startNewGame() {
        resetArena(true);
        state = GameState.PLAYING;
        playStartedMs = System.currentTimeMillis();
        totalPausedMs = 0;
        pausedAtMs = 0;
        setStatus("Go! Eat apples & watch for bonuses.", 20);
    }

    public void returnToMenu() {
        state = GameState.MENU;
        resetArena(false);
    }

    public void togglePause() {
        if (state == GameState.PLAYING) {
            state = GameState.PAUSED;
            pausedAtMs = System.currentTimeMillis();
        } else if (state == GameState.PAUSED) {
            if (pausedAtMs > 0) {
                totalPausedMs += System.currentTimeMillis() - pausedAtMs;
                pausedAtMs = 0;
            }
            state = GameState.PLAYING;
        }
    }

    public void queueDirection(Direction dir) {
        if (dir == null || state != GameState.PLAYING) {
            return;
        }
        Direction reference = directionQueue.isEmpty() ? currentDirection : directionQueue.peekLast();
        if (dir == reference || dir.isOpposite(reference)) {
            return;
        }
        if (directionQueue.size() < MAX_QUEUED_DIRS) {
            directionQueue.addLast(dir);
        }
    }

    /**
     * Advances the simulation by one logical game tick.
     */
    public void tick() {
        if (state != GameState.PLAYING) {
            return;
        }

        if (!directionQueue.isEmpty()) {
            Direction nextDir = directionQueue.pollFirst();
            if (!nextDir.isOpposite(currentDirection)) {
                currentDirection = nextDir;
            }
        }

        if (comboTicksLeft > 0) {
            comboTicksLeft--;
            if (comboTicksLeft == 0) {
                comboCount = 0;
            }
        }

        if (speedEffectTicksLeft > 0) {
            speedEffectTicksLeft--;
            if (speedEffectTicksLeft == 0) {
                speedEffectFactor = 1.0;
                speedEffectLabel = null;
            }
        }

        if (statusTicksLeft > 0) {
            statusTicksLeft--;
            if (statusTicksLeft == 0) {
                statusMessage = "";
            }
        }

        if (bonusFood != null) {
            bonusFood = bonusFood.tick();
            if (bonusFood.isExpired()) {
                bonusFood = null;
            }
        }

        Point currentHead = snake.peekFirst();
        if (currentHead == null) {
            return;
        }
        Point nextHead = currentHead.translate(currentDirection);

        if (mode == GameMode.WRAP) {
            int wx = (nextHead.x() + width) % width;
            int wy = (nextHead.y() + height) % height;
            nextHead = new Point(wx, wy);
        } else {
            if (nextHead.x() < 0 || nextHead.x() >= width || nextHead.y() < 0 || nextHead.y() >= height) {
                triggerGameOver("You hit the wall!");
                return;
            }
        }

        if (obstacles.contains(nextHead)) {
            triggerGameOver("You crashed into a rock!");
            return;
        }

        // Self-collision check: moving into the tail tip is legal if we are not growing this tick
        Point tail = snake.peekLast();
        boolean willGrow = pendingGrowth > 0
                || (regularFood != null && regularFood.position().equals(nextHead))
                || (bonusFood != null && bonusFood.position().equals(nextHead));

        if (containsSnakePoint(nextHead) && (willGrow || !nextHead.equals(tail))) {
            triggerGameOver("You ran into yourself!");
            return;
        }

        snake.addFirst(nextHead);

        boolean ateRegular = regularFood != null && regularFood.position().equals(nextHead);
        boolean ateBonus = bonusFood != null && bonusFood.position().equals(nextHead);

        if (ateRegular) {
            handleFoodEaten(regularFood.type());
            regularFood = spawnFood(FoodType.REGULAR);
            maybeSpawnBonusFood();
        } else if (ateBonus) {
            handleFoodEaten(bonusFood.type());
            bonusFood = null;
        }

        if (pendingGrowth > 0) {
            pendingGrowth--;
        } else {
            snake.removeLast();
        }

        // Victory check (board filled)
        int maxCells = width * height - obstacles.size();
        if (snake.size() >= maxCells) {
            triggerGameOver("PERFECT! Arena cleared!");
        }
    }

    public long currentTickMs() {
        long base = difficulty.baseTickMs();
        long min = difficulty.minTickMs();
        long speedDrop = (long) (level - 1) * 5L;
        long effective = Math.max(min, base - speedDrop);
        return Math.max(28L, Math.round(effective * speedEffectFactor));
    }

    public GameState state() {
        return state;
    }

    public GameMode mode() {
        return mode;
    }

    public Difficulty difficulty() {
        return difficulty;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int score() {
        return score;
    }

    public GameSnapshot snapshot() {
        int best = Math.max(score, highScoreStore.getHighScore(mode, difficulty));
        long elapsed = 0;
        if (playStartedMs > 0) {
            long endRef = (state == GameState.PAUSED && pausedAtMs > 0) ? pausedAtMs : System.currentTimeMillis();
            elapsed = Math.max(0, (endRef - playStartedMs - totalPausedMs) / 1000L);
        }
        return new GameSnapshot(
                state,
                mode,
                difficulty,
                width,
                height,
                new ArrayList<>(snake),
                currentDirection,
                regularFood,
                bonusFood,
                Collections.unmodifiableSet(new HashSet<>(obstacles)),
                score,
                best,
                newHighScore,
                level,
                foodEaten,
                comboCount,
                comboTicksLeft,
                speedEffectTicksLeft,
                speedEffectLabel,
                currentTickMs(),
                statusMessage,
                gameOverReason,
                elapsed
        );
    }

    /**
     * Places food deterministically (useful for unit tests).
     */
    public void setRegularFoodForTest(Food food) {
        this.regularFood = food;
    }

    public void setBonusFoodForTest(Food food) {
        this.bonusFood = food;
    }

    private void resetArena(boolean populate) {
        snake.clear();
        directionQueue.clear();
        obstacles.clear();
        currentDirection = Direction.RIGHT;
        pendingGrowth = 0;
        score = 0;
        newHighScore = false;
        level = 1;
        foodEaten = 0;
        comboCount = 0;
        comboTicksLeft = 0;
        speedEffectTicksLeft = 0;
        speedEffectFactor = 1.0;
        speedEffectLabel = null;
        gameOverReason = null;
        bonusFood = null;
        statusMessage = "";
        statusTicksLeft = 0;

        int startX = Math.max(3, width / 2);
        int startY = height / 2;
        snake.addLast(new Point(startX, startY));
        snake.addLast(new Point(startX - 1, startY));
        snake.addLast(new Point(startX - 2, startY));

        if (populate) {
            if (mode == GameMode.OBSTACLES) {
                generateObstacles(startX, startY);
            }
            regularFood = spawnFood(FoodType.REGULAR);
        } else {
            regularFood = null;
        }
    }

    private void generateObstacles(int safeX, int safeY) {
        int totalCells = width * height;
        int targetCount = Math.max(4, (int) Math.round(totalCells * difficulty.obstacleRatio()));
        int attempts = 0;

        while (obstacles.size() < targetCount && attempts < targetCount * 20) {
            attempts++;
            int x = 1 + random.nextInt(Math.max(1, width - 2));
            int y = 1 + random.nextInt(Math.max(1, height - 2));
            Point p = new Point(x, y);

            // Keep a generous safe runway in front of the snake spawn
            if (Math.abs(y - safeY) <= 1 && x >= safeX - 4 && x <= safeX + 5) {
                continue;
            }
            if (containsSnakePoint(p)) {
                continue;
            }
            obstacles.add(p);
        }
    }

    private void handleFoodEaten(FoodType type) {
        foodEaten++;
        if (comboTicksLeft > 0) {
            comboCount = Math.min(MAX_COMBO, comboCount + 1);
        } else {
            comboCount = 1;
        }
        comboTicksLeft = COMBO_WINDOW_TICKS;

        double comboMult = 1.0 + (comboCount - 1) * 0.25;
        int gained = (int) Math.round(type.points() * difficulty.scoreMultiplier() * comboMult);
        score += gained;
        pendingGrowth += type.growth();

        int newLevel = 1 + (foodEaten / 5);
        if (newLevel > level) {
            level = newLevel;
            setStatus("Level " + level + "! Speed increased.", 18);
        } else if (type == FoodType.GOLDEN) {
            setStatus("GOLDEN! +" + gained + " pts", 16);
        } else if (type == FoodType.SLOW) {
            speedEffectFactor = 1.45;
            speedEffectTicksLeft = 45;
            speedEffectLabel = "CALM";
            setStatus("CALM! Time slowed down +" + gained + " pts", 18);
        } else if (type == FoodType.TURBO) {
            speedEffectFactor = 0.72;
            speedEffectTicksLeft = 38;
            speedEffectLabel = "SURGE";
            setStatus("SURGE! Bonus speed +" + gained + " pts", 18);
        } else if (comboCount >= 2) {
            setStatus(comboCount + "x Combo! +" + gained + " pts", 12);
        }

        if (score > highScoreStore.getHighScore(mode, difficulty)) {
            newHighScore = true;
        }
    }

    private void maybeSpawnBonusFood() {
        if (bonusFood != null) {
            return;
        }
        if (foodEaten % 4 == 0 || random.nextDouble() < 0.22) {
            double roll = random.nextDouble();
            FoodType type = roll < 0.55 ? FoodType.GOLDEN
                    : (roll < 0.80 ? FoodType.SLOW : FoodType.TURBO);
            bonusFood = spawnFood(type);
        }
    }

    private Food spawnFood(FoodType type) {
        List<Point> free = new ArrayList<>();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Point p = new Point(x, y);
                if (containsSnakePoint(p) || obstacles.contains(p)) {
                    continue;
                }
                if (regularFood != null && regularFood.position().equals(p)) {
                    continue;
                }
                if (bonusFood != null && bonusFood.position().equals(p)) {
                    continue;
                }
                free.add(p);
            }
        }
        if (free.isEmpty()) {
            return null;
        }
        Point chosen = free.get(random.nextInt(free.size()));
        return new Food(chosen, type, type.lifetimeTicks(), type.lifetimeTicks());
    }

    private boolean containsSnakePoint(Point p) {
        for (Point seg : snake) {
            if (seg.equals(p)) {
                return true;
            }
        }
        return false;
    }

    private void triggerGameOver(String reason) {
        state = GameState.GAME_OVER;
        gameOverReason = reason;
        if (highScoreStore.recordScore(mode, difficulty, score)) {
            newHighScore = true;
        }
    }

    private void setStatus(String message, int ticks) {
        this.statusMessage = message;
        this.statusTicksLeft = ticks;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
