package com.snakebyte.terminal;

import com.snakebyte.terminal.TerminalProfile.ColorSupport;

/**
 * Curated color palettes that automatically degrade from true-color (24-bit)
 * to 256-color, 16-color, or pure unstyled text.
 */
public enum Theme {
    BLACK(
            "Black",
            new Color(255, 255, 255, 231, 97),    // title
            new Color(82, 82, 91, 240, 90),       // border
            new Color(0, 0, 0, 16, 40),           // boardA (pure black bg)
            new Color(0, 0, 0, 16, 40),           // boardB (pure black bg)
            new Color(134, 239, 172, 120, 92),    // snakeHead
            new Color(34, 197, 94, 41, 32),       // snakeBodyA
            new Color(34, 197, 94, 41, 32),       // snakeBodyB
            new Color(248, 113, 113, 203, 91),    // foodRegular
            new Color(250, 204, 21, 220, 93),     // foodGolden
            new Color(96, 165, 250, 75, 94),      // foodSlow
            new Color(192, 132, 252, 177, 95),    // foodTurbo
            new Color(113, 113, 122, 244, 90),    // obstacle
            new Color(228, 228, 231, 252, 97),    // text
            new Color(113, 113, 122, 244, 90),    // muted
            new Color(255, 255, 255, 231, 97),    // accent
            new Color(248, 113, 113, 203, 91)     // danger
    ),
    EMERALD(
            "Emerald",
            new Color(16, 185, 129, 42, 32),      // title
            new Color(52, 211, 153, 78, 92),      // border
            new Color(16, 28, 24, 234, 40),       // boardA (bg)
            new Color(20, 34, 30, 235, 40),       // boardB (bg)
            new Color(110, 231, 183, 121, 92),    // snakeHead
            new Color(34, 197, 94, 41, 32),       // snakeBodyA
            new Color(21, 128, 61, 28, 32),       // snakeBodyB
            new Color(244, 63, 94, 197, 91),      // foodRegular
            new Color(250, 204, 21, 220, 93),     // foodGolden
            new Color(56, 189, 248, 75, 96),      // foodSlow
            new Color(192, 132, 252, 177, 95),    // foodTurbo
            new Color(100, 116, 139, 242, 90),    // obstacle
            new Color(226, 232, 240, 252, 97),    // text
            new Color(148, 163, 184, 246, 37),    // muted
            new Color(250, 204, 21, 220, 93),     // accent
            new Color(248, 113, 113, 203, 91)     // danger
    ),
    CYBERPUNK(
            "Cyberpunk",
            new Color(34, 211, 238, 51, 96),      // title
            new Color(232, 121, 249, 207, 95),    // border
            new Color(19, 15, 32, 234, 40),       // boardA
            new Color(26, 20, 42, 235, 40),       // boardB
            new Color(103, 232, 249, 87, 96),     // snakeHead
            new Color(6, 182, 212, 44, 36),       // snakeBodyA
            new Color(14, 116, 144, 31, 34),      // snakeBodyB
            new Color(244, 114, 182, 205, 95),    // foodRegular
            new Color(253, 224, 71, 227, 93),     // foodGolden
            new Color(163, 230, 53, 155, 92),     // foodSlow
            new Color(251, 146, 60, 209, 93),     // foodTurbo
            new Color(107, 114, 128, 243, 90),    // obstacle
            new Color(241, 245, 249, 255, 97),    // text
            new Color(148, 163, 184, 246, 37),    // muted
            new Color(232, 121, 249, 207, 95),    // accent
            new Color(251, 113, 133, 204, 91)     // danger
    ),
    AMBER(
            "Amber",
            new Color(251, 191, 36, 214, 93),     // title
            new Color(217, 119, 6, 172, 33),      // border
            new Color(28, 20, 10, 234, 40),       // boardA
            new Color(36, 26, 12, 235, 40),       // boardB
            new Color(254, 240, 138, 229, 93),    // snakeHead
            new Color(245, 158, 11, 214, 33),     // snakeBodyA
            new Color(180, 83, 9, 130, 33),       // snakeBodyB
            new Color(248, 113, 113, 203, 91),    // foodRegular
            new Color(255, 255, 255, 231, 97),    // foodGolden
            new Color(125, 211, 252, 117, 96),    // foodSlow
            new Color(167, 243, 208, 158, 92),    // foodTurbo
            new Color(120, 113, 108, 242, 90),    // obstacle
            new Color(254, 243, 199, 230, 97),    // text
            new Color(180, 155, 110, 179, 37),    // muted
            new Color(251, 191, 36, 214, 93),     // accent
            new Color(239, 68, 68, 196, 91)       // danger
    ),
    MONO(
            "Mono",
            new Color(255, 255, 255, 231, 97),    // title
            new Color(161, 161, 170, 248, 37),    // border
            new Color(18, 18, 20, 234, 40),       // boardA
            new Color(26, 26, 30, 235, 40),       // boardB
            new Color(255, 255, 255, 231, 97),    // snakeHead
            new Color(212, 212, 216, 252, 37),    // snakeBodyA
            new Color(113, 113, 122, 244, 90),    // snakeBodyB
            new Color(255, 255, 255, 231, 97),    // foodRegular
            new Color(255, 255, 255, 231, 97),    // foodGolden
            new Color(212, 212, 216, 252, 37),    // foodSlow
            new Color(244, 244, 245, 254, 97),    // foodTurbo
            new Color(82, 82, 91, 240, 90),       // obstacle
            new Color(244, 244, 245, 254, 97),    // text
            new Color(161, 161, 170, 246, 90),    // muted
            new Color(255, 255, 255, 231, 97),    // accent
            new Color(228, 228, 231, 253, 97)     // danger
    );

    public record Color(int r, int g, int b, int c256, int c16) {
        public String fg(ColorSupport support) {
            return switch (support) {
                case TRUE_COLOR -> "\033[38;2;" + r + ";" + g + ";" + b + "m";
                case ANSI_256 -> "\033[38;5;" + c256 + "m";
                case ANSI_16 -> "\033[" + c16 + "m";
                case NONE -> "";
            };
        }

        public String bg(ColorSupport support) {
            return switch (support) {
                case TRUE_COLOR -> "\033[48;2;" + r + ";" + g + ";" + b + "m";
                case ANSI_256 -> "\033[48;5;" + c256 + "m";
                case ANSI_16 -> "\033[" + c16 + "m";
                case NONE -> "";
            };
        }
    }

    public static final String RESET = "\033[0m";
    public static final String BOLD = "\033[1m";
    public static final String DIM = "\033[2m";

    private final String label;
    public final Color title;
    public final Color border;
    public final Color boardA;
    public final Color boardB;
    public final Color snakeHead;
    public final Color snakeBodyA;
    public final Color snakeBodyB;
    public final Color foodRegular;
    public final Color foodGolden;
    public final Color foodSlow;
    public final Color foodTurbo;
    public final Color obstacle;
    public final Color text;
    public final Color muted;
    public final Color accent;
    public final Color danger;

    Theme(String label,
          Color title,
          Color border,
          Color boardA,
          Color boardB,
          Color snakeHead,
          Color snakeBodyA,
          Color snakeBodyB,
          Color foodRegular,
          Color foodGolden,
          Color foodSlow,
          Color foodTurbo,
          Color obstacle,
          Color text,
          Color muted,
          Color accent,
          Color danger) {
        this.label = label;
        this.title = title;
        this.border = border;
        this.boardA = boardA;
        this.boardB = boardB;
        this.snakeHead = snakeHead;
        this.snakeBodyA = snakeBodyA;
        this.snakeBodyB = snakeBodyB;
        this.foodRegular = foodRegular;
        this.foodGolden = foodGolden;
        this.foodSlow = foodSlow;
        this.foodTurbo = foodTurbo;
        this.obstacle = obstacle;
        this.text = text;
        this.muted = muted;
        this.accent = accent;
        this.danger = danger;
    }

    public String label() {
        return label;
    }

    public Theme next() {
        Theme[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    public static Theme fromName(String name) {
        if (name == null) {
            return BLACK;
        }
        for (Theme t : values()) {
            if (t.name().equalsIgnoreCase(name.trim())) {
                return t;
            }
        }
        return BLACK;
    }
}
