package com.snakebyte.render;

import com.snakebyte.model.Difficulty;
import com.snakebyte.model.Direction;
import com.snakebyte.model.Food;
import com.snakebyte.model.FoodType;
import com.snakebyte.model.GameMode;
import com.snakebyte.model.GameSnapshot;
import com.snakebyte.model.GameState;
import com.snakebyte.model.Point;
import com.snakebyte.terminal.TerminalProfile;
import com.snakebyte.terminal.TerminalProfile.ColorSupport;
import com.snakebyte.terminal.Theme;
import com.snakebyte.terminal.Theme.Color;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Flicker-free terminal renderer supporting true-color, 256-color, 16-color,
 * monochrome/NO_COLOR, Unicode box-drawing, and pure ASCII fallback.
 */
public final class GameRenderer {
    public static final int MIN_TERM_COLS = 52;
    public static final int MIN_TERM_ROWS = 18;

    private final StringBuilder sb = new StringBuilder(16384);
    private boolean ansiCursor = true;
    private String screenBg = "";

    public String render(GameSnapshot snap,
                         TerminalProfile profile,
                         Theme theme,
                         int termCols,
                         int termRows,
                         long frameCount) {
        sb.setLength(0);
        this.ansiCursor = profile.ansiCursorSupported();
        ColorSupport cs = profile.colorSupport();
        boolean unicode = profile.unicodeSupported();
        this.screenBg = (cs != ColorSupport.NONE) ? theme.boardA.bg(cs) : "";

        if (profile.ansiCursorSupported()) {
            // Begin synchronized frame update (eliminates tearing/vibration in modern terminals)
            sb.append("\033[?2026h\033[H").append(screenBg);
        } else {
            sb.append("\n\n");
        }

        if (termCols < MIN_TERM_COLS || termRows < MIN_TERM_ROWS) {
            renderTooSmall(termCols, termRows, cs, theme);
            return sb.toString();
        }

        int boardInnerCols = snap.width() * 2;
        int boxWidth = boardInnerCols;
        int leftPad = Math.max(0, (termCols - boxWidth) / 2);

        // Estimate total rendered lines for vertical centering
        int totalLines = snap.height() + 4;
        int topPad = Math.max(0, (termRows - totalLines) / 2);

        for (int i = 0; i < topPad; i++) {
            clearLine();
        }

        switch (snap.state()) {
            case MENU -> renderMenu(snap, profile, theme, termCols, termRows, leftPad, boxWidth, frameCount);
            case PLAYING, PAUSED, GAME_OVER -> renderPlayfield(snap, profile, theme, leftPad, boxWidth, frameCount);
        }

        // Clear any leftover lines below our frame using the theme background, then end synchronized update
        if (profile.ansiCursorSupported()) {
            sb.append(screenBg).append("\033[J");
            if (cs != ColorSupport.NONE) {
                sb.append(Theme.RESET);
            }
            sb.append("\033[?2026l");
        }
        return sb.toString();
    }

    private void renderTooSmall(int cols, int rows, ColorSupport cs, Theme theme) {
        sb.append(fg(theme.danger, cs)).append(bold(cs))
                .append("Terminal too small (").append(cols).append("x").append(rows).append(")")
                .append(reset(cs));
        clearLine();
        sb.append(fg(theme.muted, cs))
                .append("Please resize to at least ").append(MIN_TERM_COLS).append("x").append(MIN_TERM_ROWS)
                .append(" (Press Q to quit).")
                .append(reset(cs));
        clearLine();
        if (cs != ColorSupport.NONE) {
            sb.append("\033[J");
        }
    }

    private void renderMenu(GameSnapshot snap,
                            TerminalProfile profile,
                            Theme theme,
                            int termCols,
                            int termRows,
                            int leftPad,
                            int boxWidth,
                            long frameCount) {
        ColorSupport cs = profile.colorSupport();
        boolean unicode = profile.unicodeSupported();

        String tl = unicode ? "╭" : "+";
        String tr = unicode ? "╮" : "+";
        String bl = unicode ? "╰" : "+";
        String br = unicode ? "╯" : "+";
        String h = unicode ? "─" : "-";
        String v = unicode ? "│" : "|";

        int menuWidth = Math.max(46, Math.min(boxWidth, termCols - 2));
        int menuPad = Math.max(0, (termCols - menuWidth) / 2);
        int inner = menuWidth - 2;

        // Top border
        appendPad(menuPad);
        sb.append(fg(theme.border, cs)).append(tl).append(h.repeat(inner)).append(tr).append(reset(cs));
        clearLine();

        // Title block
        appendMenuRow(menuPad, inner, v, "", cs, theme);
        appendMenuRowCentered(menuPad, inner, v, "S N A K E B Y T E", theme.title, true, cs, theme);
        appendMenuRowCentered(menuPad, inner, v, "Terminal Edition", theme.muted, false, cs, theme);
        appendMenuRow(menuPad, inner, v, "", cs, theme);

        // Animated mini snake decoration
        int decoLen = Math.min(20, inner - 6);
        int headPos = (int) ((frameCount / 4) % Math.max(1, decoLen));
        StringBuilder deco = new StringBuilder();
        for (int i = 0; i < decoLen; i++) {
            int dist = (headPos - i + decoLen) % decoLen;
            if (dist == 0) {
                deco.append(unicode ? "█" : "O");
            } else if (dist <= 5) {
                deco.append(unicode ? "█" : "o");
            } else if (i == (headPos + decoLen / 2) % decoLen) {
                deco.append(unicode ? "●" : "*");
            } else {
                deco.append(" ");
            }
        }
        appendMenuRowCentered(menuPad, inner, v, deco.toString(), theme.snakeHead, false, cs, theme);
        appendMenuRow(menuPad, inner, v, "", cs, theme);

        // Settings summary
        appendMenuOptionRow(menuPad, inner, v, "[Enter / Space]", "PLAY", theme.accent, cs, theme);
        appendMenuOptionRow(menuPad, inner, v, "[M] Mode", snap.mode().label() + " (" + snap.mode().description() + ")", theme.text, cs, theme);
        appendMenuOptionRow(menuPad, inner, v, "[F] Difficulty", snap.difficulty().label() + "  (1-4)", theme.text, cs, theme);
        appendMenuOptionRow(menuPad, inner, v, "[T] Theme", theme.label(), theme.text, cs, theme);
        appendMenuOptionRow(menuPad, inner, v, "[G] Glyphs", unicode ? "Unicode" : "ASCII", theme.text, cs, theme);
        appendMenuRow(menuPad, inner, v, "", cs, theme);

        String bestText = "Best (" + snap.mode().label() + "/" + snap.difficulty().label() + "): " + snap.highScore();
        appendMenuRowCentered(menuPad, inner, v, bestText, theme.accent, false, cs, theme);
        appendMenuRow(menuPad, inner, v, "", cs, theme);

        // Controls
        appendMenuRowCentered(menuPad, inner, v, "Move: Arrows / WASD / HJKL", theme.muted, false, cs, theme);
        appendMenuRowCentered(menuPad, inner, v, "Pause: P/Space   Restart: R   Quit: Q", theme.muted, false, cs, theme);
        appendMenuRow(menuPad, inner, v, "", cs, theme);

        // Bottom border
        appendPad(menuPad);
        sb.append(fg(theme.border, cs)).append(bl).append(h.repeat(inner)).append(br).append(reset(cs));
        clearLine();
    }

    private void appendMenuRow(int pad, int inner, String v, String text, ColorSupport cs, Theme theme) {
        appendPad(pad);
        sb.append(fg(theme.border, cs)).append(v).append(reset(cs));
        sb.append(padRight(text, inner));
        sb.append(fg(theme.border, cs)).append(v).append(reset(cs));
        clearLine();
    }

    private void appendMenuRowCentered(int pad, int inner, String v, String text, Color color, boolean isBold, ColorSupport cs, Theme theme) {
        String clipped = text.length() > inner ? text.substring(0, inner) : text;
        int left = Math.max(0, (inner - clipped.length()) / 2);
        int right = Math.max(0, inner - left - clipped.length());

        appendPad(pad);
        sb.append(fg(theme.border, cs)).append(v).append(reset(cs));
        sb.append(" ".repeat(left));
        sb.append(fg(color, cs));
        if (isBold) {
            sb.append(bold(cs));
        }
        sb.append(clipped).append(reset(cs));
        sb.append(" ".repeat(right));
        sb.append(fg(theme.border, cs)).append(v).append(reset(cs));
        clearLine();
    }

    private void appendMenuOptionRow(int pad, int inner, String v, String keyLabel, String value, Color valueColor, ColorSupport cs, Theme theme) {
        int contentWidth = Math.max(10, inner - 6);
        int keyCol = 18;
        String keyPart = padRight(keyLabel, keyCol);
        String valPart = value;
        if (keyPart.length() + valPart.length() > contentWidth) {
            valPart = valPart.substring(0, Math.max(0, contentWidth - keyPart.length()));
        }
        int trailing = Math.max(0, inner - 3 - keyPart.length() - valPart.length());

        appendPad(pad);
        sb.append(fg(theme.border, cs)).append(v).append(reset(cs));
        sb.append("   ");
        sb.append(fg(theme.accent, cs)).append(keyPart).append(reset(cs));
        sb.append(fg(valueColor, cs)).append(valPart).append(reset(cs));
        sb.append(" ".repeat(trailing));
        sb.append(fg(theme.border, cs)).append(v).append(reset(cs));
        clearLine();
    }

    private void renderPlayfield(GameSnapshot snap,
                                 TerminalProfile profile,
                                 Theme theme,
                                 int leftPad,
                                 int boxWidth,
                                 long frameCount) {
        ColorSupport cs = profile.colorSupport();
        boolean unicode = profile.unicodeSupported();
        boolean useBg = cs == ColorSupport.TRUE_COLOR || cs == ColorSupport.ANSI_256;

        String tl = unicode ? "╭" : "+";
        String tr = unicode ? "╮" : "+";
        String bl = unicode ? "╰" : "+";
        String br = unicode ? "╯" : "+";
        String h = unicode ? "─" : "-";
        String v = unicode ? "│" : "|";

        int boardInnerCols = snap.width() * 2;

        // Top HUD line 1: Brand + Score + Best + Level + Length
        appendPad(leftPad);
        String titleStr = bold(cs) + fg(theme.title, cs) + "SNAKEBYTE" + reset(cs);
        String modeTag = fg(theme.muted, cs) + "[" + snap.mode().label() + " · " + snap.difficulty().label() + "]" + reset(cs);
        sb.append(titleStr).append("  ").append(modeTag);
        clearLine();

        // Top HUD line 2: Stats
        appendPad(leftPad);
        StringBuilder statsPlain = new StringBuilder();
        statsPlain.append("SCORE ").append(snap.score())
                .append("  BEST ").append(snap.highScore())
                .append("  LVL ").append(snap.level())
                .append("  LEN ").append(snap.snake().size());
        if (snap.comboCount() > 1) {
            statsPlain.append("  x").append(snap.comboCount()).append(" COMBO");
        }
        sb.append(fg(theme.text, cs)).append(bold(cs)).append("SCORE ").append(reset(cs))
                .append(fg(theme.accent, cs)).append(bold(cs)).append(snap.score()).append(reset(cs))
                .append(fg(theme.muted, cs)).append("  │  ").append(reset(cs))
                .append(fg(theme.text, cs)).append("BEST ").append(reset(cs))
                .append(fg(theme.text, cs)).append(snap.highScore()).append(reset(cs))
                .append(fg(theme.muted, cs)).append("  │  ").append(reset(cs))
                .append(fg(theme.text, cs)).append("LVL ").append(reset(cs))
                .append(fg(theme.text, cs)).append(snap.level()).append(reset(cs))
                .append(fg(theme.muted, cs)).append("  │  ").append(reset(cs))
                .append(fg(theme.text, cs)).append("LEN ").append(reset(cs))
                .append(fg(theme.text, cs)).append(snap.snake().size()).append(reset(cs));

        if (snap.comboCount() > 1 && snap.comboTicksLeft() > 0) {
            sb.append(fg(theme.accent, cs)).append(bold(cs))
                    .append("  ").append(snap.comboCount()).append("x").append(reset(cs));
        }
        if (snap.speedEffectLabel() != null && snap.speedEffectTicksLeft() > 0) {
            sb.append("  ").append(fg(theme.foodSlow, cs)).append("[")
                    .append(snap.speedEffectLabel()).append("]").append(reset(cs));
        }
        clearLine();

        // Borderless playfield (full-screen edge-to-edge)
        List<Point> snake = snap.snake();
        Map<Point, Integer> snakeIndex = new HashMap<>(snake.size() * 2);
        for (int i = 0; i < snake.size(); i++) {
            snakeIndex.putIfAbsent(snake.get(i), i);
        }

        Food regularFood = snap.regularFood();
        Food bonusFood = snap.bonusFood();

        int overlayCenterY = snap.height() / 2;
        String[] overlayLines = buildOverlayLines(snap, unicode);

        for (int y = 0; y < snap.height(); y++) {
            appendPad(leftPad);

            // Render overlay card centered over the board for PAUSED / GAME_OVER
            if (overlayLines != null && y >= overlayCenterY - (overlayLines.length / 2)
                    && y < overlayCenterY - (overlayLines.length / 2) + overlayLines.length) {
                int idx = y - (overlayCenterY - (overlayLines.length / 2));
                String line = overlayLines[idx];
                int padBox = Math.max(0, (boardInnerCols - line.length()) / 2);
                int rightBox = Math.max(0, boardInnerCols - padBox - line.length());
                Color lineColor = (idx == 1 && snap.state() == GameState.GAME_OVER)
                        ? theme.danger
                        : (idx == 1 ? theme.accent : theme.text);

                if (useBg) {
                    sb.append(theme.boardA.bg(cs));
                }
                sb.append(" ".repeat(padBox));
                if (idx == 0 || idx == overlayLines.length - 1) {
                    sb.append(fg(theme.border, cs)).append(line);
                } else {
                    String leftWall = line.substring(0, 1);
                    String mid = line.substring(1, line.length() - 1);
                    String rightWall = line.substring(line.length() - 1);
                    sb.append(fg(theme.border, cs)).append(leftWall);
                    sb.append(fg(lineColor, cs));
                    if (idx == 1) {
                        sb.append(bold(cs));
                    }
                    sb.append(mid).append(reset(cs));
                    if (useBg) {
                        sb.append(theme.boardA.bg(cs));
                    }
                    sb.append(fg(theme.border, cs)).append(rightWall);
                }
                sb.append(reset(cs));
                if (useBg) {
                    sb.append(theme.boardA.bg(cs));
                }
                sb.append(" ".repeat(rightBox));
                sb.append(reset(cs));
            } else {
                for (int x = 0; x < snap.width(); x++) {
                    Point p = new Point(x, y);
                    boolean altTile = ((x + y) & 1) == 1;
                    String bg = useBg ? (altTile ? theme.boardB.bg(cs) : theme.boardA.bg(cs)) : "";

                    Integer segIdx = snakeIndex.get(p);
                    if (segIdx != null) {
                        if (segIdx == 0) {
                            String headGlyph = headGlyph(unicode, snap.state() == GameState.GAME_OVER);
                            Color headColor = snap.state() == GameState.GAME_OVER ? theme.danger : theme.snakeHead;
                            sb.append(bg).append(fg(headColor, cs)).append(bold(cs)).append(headGlyph).append(reset(cs));
                        } else {
                            String bodyGlyph = unicode ? "██" : "oo";
                            sb.append(bg).append(fg(theme.snakeBodyA, cs)).append(bodyGlyph).append(reset(cs));
                        }
                    } else if (snap.obstacles().contains(p)) {
                        String wallGlyph = unicode ? "▓▓" : "##";
                        sb.append(bg).append(fg(theme.obstacle, cs)).append(wallGlyph).append(reset(cs));
                    } else if (regularFood != null && regularFood.position().equals(p)) {
                        String foodGlyph = unicode ? "● " : "* ";
                        sb.append(bg).append(fg(theme.foodRegular, cs)).append(bold(cs)).append(foodGlyph).append(reset(cs));
                    } else if (bonusFood != null && bonusFood.position().equals(p)) {
                        boolean blink = bonusFood.lifetimeRatio() < 0.3 && (frameCount / 6) % 2 == 0;
                        Color bColor = switch (bonusFood.type()) {
                            case GOLDEN -> theme.foodGolden;
                            case SLOW -> theme.foodSlow;
                            case TURBO -> theme.foodTurbo;
                            default -> theme.foodRegular;
                        };
                        String bGlyph = bonusGlyph(bonusFood.type(), unicode, blink);
                        sb.append(bg).append(fg(bColor, cs)).append(bold(cs)).append(bGlyph).append(reset(cs));
                    } else {
                        String empty = unicode ? "  " : (altTile ? "  " : "  ");
                        sb.append(bg).append(empty).append(reset(cs));
                    }
                }
            }

            clearLine();
        }

        // Status / Bonus countdown bar
        appendPad(leftPad);
        if (bonusFood != null && bonusFood.totalTicks() > 0 && snap.state() == GameState.PLAYING) {
            int barLen = Math.min(20, Math.max(8, boardInnerCols - 22));
            int filled = (int) Math.round(bonusFood.lifetimeRatio() * barLen);
            String bar = (unicode ? "█" : "#").repeat(Math.max(0, filled))
                    + (unicode ? "░" : ".").repeat(Math.max(0, barLen - filled));
            Color bc = bonusFood.type() == FoodType.GOLDEN ? theme.foodGolden
                    : (bonusFood.type() == FoodType.SLOW ? theme.foodSlow : theme.foodTurbo);
            sb.append(fg(bc, cs)).append(bold(cs)).append(bonusFood.type().label().toUpperCase())
                    .append(" ").append(bar).append(reset(cs));
        } else if (snap.statusMessage() != null && !snap.statusMessage().isBlank()) {
            sb.append(fg(theme.accent, cs)).append(snap.statusMessage()).append(reset(cs));
        }
        clearLine();

        // Bottom control bar
        appendPad(leftPad);
        String controls = "Arrows/WASD/HJKL Move  •  P/Space Pause  •  R Restart  •  T Theme  •  G Glyphs  •  Q Quit";
        if (!unicode) {
            controls = "Arrows/WASD/HJKL Move | P/Space Pause | R Restart | T Theme | G Glyphs | Q Quit";
        }
        if (controls.length() > boxWidth) {
            controls = "WASD/Arrows Move | P Pause | R Restart | T Theme | Q Quit";
        }
        sb.append(fg(theme.muted, cs)).append(controls).append(reset(cs));
        clearLine();
    }

    private String[] buildOverlayLines(GameSnapshot snap, boolean unicode) {
        String tl = unicode ? "╔" : "+";
        String tr = unicode ? "╗" : "+";
        String bl = unicode ? "╚" : "+";
        String br = unicode ? "╝" : "+";
        String h = unicode ? "═" : "-";
        String v = unicode ? "║" : "|";

        if (snap.state() == GameState.PAUSED) {
            int w = 26;
            return new String[]{
                    tl + h.repeat(w) + tr,
                    v + padCenter("PAUSED", w) + v,
                    v + " ".repeat(w) + v,
                    v + padRight("  [P / Space] Resume", w) + v,
                    v + padRight("  [R] Restart   [M] Menu", w) + v,
                    v + padRight("  [Q] Quit", w) + v,
                    bl + h.repeat(w) + br
            };
        }
        if (snap.state() == GameState.GAME_OVER) {
            int w = 28;
            String scoreLine = padCenter("Score: " + snap.score() + (snap.newHighScore() ? "  NEW BEST!" : ""), w);
            String reasonLine = padCenter(snap.gameOverReason() == null ? "Game Over" : snap.gameOverReason(), w);
            String metaLine = padCenter("Len " + snap.snake().size() + " | Lvl " + snap.level() + " | " + snap.elapsedSeconds() + "s", w);
            return new String[]{
                    tl + h.repeat(w) + tr,
                    v + padCenter("GAME OVER", w) + v,
                    v + reasonLine + v,
                    v + scoreLine + v,
                    v + metaLine + v,
                    v + " ".repeat(w) + v,
                    v + padCenter("[R / Enter] Play Again", w) + v,
                    v + padCenter("[M] Menu      [Q] Quit", w) + v,
                    bl + h.repeat(w) + br
            };
        }
        return null;
    }

    private static String headGlyph(boolean unicode, boolean dead) {
        if (dead) {
            return "XX";
        }
        return unicode ? "██" : "OO";
    }

    private static String bonusGlyph(FoodType type, boolean unicode, boolean blink) {
        if (blink) {
            return "  ";
        }
        if (!unicode) {
            return switch (type) {
                case GOLDEN -> "$ ";
                case SLOW -> "S ";
                case TURBO -> "T ";
                default -> "* ";
            };
        }
        return switch (type) {
            case GOLDEN -> "★ ";
            case SLOW -> "❄ ";
            case TURBO -> "⚡";
            default -> "● ";
        };
    }

    private void appendPad(int count) {
        if (count > 0) {
            sb.append(" ".repeat(count));
        }
    }

    private void clearLine() {
        if (ansiCursor) {
            sb.append(screenBg).append("\033[K\r\n").append(screenBg);
        } else {
            sb.append("\n");
        }
    }

    private static String fg(Color c, ColorSupport cs) {
        return c.fg(cs);
    }

    private static String bold(ColorSupport cs) {
        return cs == ColorSupport.NONE ? "" : Theme.BOLD;
    }

    private String reset(ColorSupport cs) {
        return cs == ColorSupport.NONE ? "" : Theme.RESET + screenBg;
    }

    private static String padRight(String s, int width) {
        if (s.length() >= width) {
            return s.substring(0, width);
        }
        return s + " ".repeat(width - s.length());
    }

    private static String padCenter(String s, int width) {
        if (s.length() >= width) {
            return s.substring(0, width);
        }
        int left = (width - s.length()) / 2;
        int right = width - left - s.length();
        return " ".repeat(left) + s + " ".repeat(right);
    }
}
