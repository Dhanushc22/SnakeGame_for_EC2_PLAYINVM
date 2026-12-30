package com.snakebyte.terminal;

/**
 * Semantic keyboard events decoded from raw terminal input.
 */
public enum InputEvent {
    UP,
    DOWN,
    LEFT,
    RIGHT,
    CONFIRM,
    PAUSE,
    RESTART,
    QUIT,
    CYCLE_MODE,
    CYCLE_DIFFICULTY,
    CYCLE_THEME,
    TOGGLE_GLYPHS,
    SELECT_EASY,
    SELECT_NORMAL,
    SELECT_HARD,
    SELECT_INSANE
}
