package com.snakebyte.terminal;

import java.util.ArrayList;
import java.util.List;

/**
 * Stateful decoder converting raw terminal byte sequences into {@link InputEvent}s.
 * Supports ANSI CSI arrows (ESC [ A/B/C/D), application arrows (ESC O A/B/C/D),
 * WASD, Vim HJKL, and control keys.
 */
public final class InputDecoder {
    private enum State {
        NORMAL,
        ESC,
        CSI,
        SS3
    }

    private State state = State.NORMAL;

    public List<InputEvent> feed(byte[] buffer, int length) {
        List<InputEvent> events = new ArrayList<>();
        for (int i = 0; i < length; i++) {
            int b = buffer[i] & 0xFF;
            InputEvent ev = feedByte(b);
            if (ev != null) {
                events.add(ev);
            }
        }
        return events;
    }

    public InputEvent feedByte(int b) {
        switch (state) {
            case NORMAL -> {
                if (b == 0x1B) { // ESC
                    state = State.ESC;
                    return null;
                }
                if (b == 3) { // Ctrl+C
                    return InputEvent.QUIT;
                }
                return mapPlainByte(b);
            }
            case ESC -> {
                if (b == '[') {
                    state = State.CSI;
                    return null;
                }
                if (b == 'O') {
                    state = State.SS3;
                    return null;
                }
                // Bare ESC followed by another key: reset and process that key
                state = State.NORMAL;
                if (b == 0x1B) {
                    state = State.ESC;
                    return null;
                }
                return mapPlainByte(b);
            }
            case CSI -> {
                // Skip parameter/intermediate bytes (e.g. "1;5A")
                if ((b >= '0' && b <= '9') || b == ';' || b == '?') {
                    return null;
                }
                state = State.NORMAL;
                return mapArrowFinal(b);
            }
            case SS3 -> {
                state = State.NORMAL;
                return mapArrowFinal(b);
            }
        }
        return null;
    }

    /**
     * Call when an idle pause occurs after an ESC byte so lone ESC can be treated cleanly.
     */
    public InputEvent flushPendingEscape() {
        if (state == State.ESC) {
            state = State.NORMAL;
            return InputEvent.PAUSE;
        }
        return null;
    }

    private InputEvent mapArrowFinal(int b) {
        return switch (b) {
            case 'A' -> InputEvent.UP;
            case 'B' -> InputEvent.DOWN;
            case 'C' -> InputEvent.RIGHT;
            case 'D' -> InputEvent.LEFT;
            default -> null;
        };
    }

    private InputEvent mapPlainByte(int b) {
        return switch (b) {
            case 'w', 'W', 'k', 'K' -> InputEvent.UP;
            case 's', 'S', 'j', 'J' -> InputEvent.DOWN;
            case 'a', 'A', 'h', 'H' -> InputEvent.LEFT;
            case 'd', 'D', 'l', 'L' -> InputEvent.RIGHT;
            case '\r', '\n' -> InputEvent.CONFIRM;
            case ' ', 'p', 'P' -> InputEvent.PAUSE;
            case 'r', 'R' -> InputEvent.RESTART;
            case 'q', 'Q' -> InputEvent.QUIT;
            case 'm', 'M' -> InputEvent.CYCLE_MODE;
            case 'f', 'F' -> InputEvent.CYCLE_DIFFICULTY;
            case 't', 'T' -> InputEvent.CYCLE_THEME;
            case 'g', 'G' -> InputEvent.TOGGLE_GLYPHS;
            case '1' -> InputEvent.SELECT_EASY;
            case '2' -> InputEvent.SELECT_NORMAL;
            case '3' -> InputEvent.SELECT_HARD;
            case '4' -> InputEvent.SELECT_INSANE;
            default -> null;
        };
    }
}
