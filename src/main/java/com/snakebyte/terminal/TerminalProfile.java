package com.snakebyte.terminal;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

/**
 * Detects terminal capabilities (color depth, UTF-8 glyph support, dimensions)
 * so the game renders cleanly across macOS, Linux, Windows, tmux, screen, and VS Code.
 */
public final class TerminalProfile {
    public enum ColorSupport {
        NONE,
        ANSI_16,
        ANSI_256,
        TRUE_COLOR
    }

    public enum OsType {
        MAC,
        LINUX,
        WINDOWS,
        OTHER
    }

    private final OsType os;
    private final ColorSupport colorSupport;
    private final boolean unicodeSupported;
    private final boolean ansiCursorSupported;
    private final String termName;

    public TerminalProfile(OsType os,
                           ColorSupport colorSupport,
                           boolean unicodeSupported,
                           boolean ansiCursorSupported,
                           String termName) {
        this.os = os;
        this.colorSupport = colorSupport;
        this.unicodeSupported = unicodeSupported;
        this.ansiCursorSupported = ansiCursorSupported;
        this.termName = termName;
    }

    public OsType os() {
        return os;
    }

    public ColorSupport colorSupport() {
        return colorSupport;
    }

    public boolean unicodeSupported() {
        return unicodeSupported;
    }

    public boolean ansiCursorSupported() {
        return ansiCursorSupported;
    }

    public String termName() {
        return termName;
    }

    public boolean supportsColor() {
        return colorSupport != ColorSupport.NONE;
    }

    public TerminalProfile withColorSupport(ColorSupport override) {
        return new TerminalProfile(os, override, unicodeSupported, ansiCursorSupported, termName);
    }

    public TerminalProfile withUnicode(boolean unicode) {
        return new TerminalProfile(os, colorSupport, unicode, ansiCursorSupported, termName);
    }

    public static TerminalProfile detect(boolean forceAscii, boolean forceNoColor) {
        Map<String, String> env = System.getenv();
        OsType os = detectOs();
        String term = safeLower(env.get("TERM"));
        String colorTerm = safeLower(env.get("COLORTERM"));

        boolean isDumb = term.equals("dumb");
        boolean ansiCursor = !isDumb;

        ColorSupport color;
        if (forceNoColor || isDumb || env.containsKey("NO_COLOR")) {
            color = ColorSupport.NONE;
        } else if (colorTerm.contains("truecolor") || colorTerm.contains("24bit")
                || env.containsKey("WT_SESSION")
                || env.getOrDefault("TERM_PROGRAM", "").equalsIgnoreCase("iTerm.app")
                || env.getOrDefault("TERM_PROGRAM", "").equalsIgnoreCase("Apple_Terminal")
                || env.getOrDefault("TERM_PROGRAM", "").equalsIgnoreCase("vscode")
                || env.getOrDefault("TERM_PROGRAM", "").equalsIgnoreCase("WarpTerminal")
                || env.getOrDefault("TERM_PROGRAM", "").equalsIgnoreCase("ghostty")
                || env.getOrDefault("TERM_PROGRAM", "").equalsIgnoreCase("WezTerm")
                || term.contains("truecolor")
                || term.contains("direct")
                || term.contains("kitty")
                || term.contains("alacritty")) {
            color = ColorSupport.TRUE_COLOR;
        } else if (term.contains("256color") || term.contains("xterm") || term.contains("screen")
                || term.contains("tmux") || term.contains("rxvt")) {
            color = ColorSupport.ANSI_256;
        } else if (term.isEmpty() && os == OsType.WINDOWS) {
            color = ColorSupport.ANSI_16;
        } else if (!term.isEmpty()) {
            color = ColorSupport.ANSI_16;
        } else {
            color = ColorSupport.NONE;
        }

        boolean unicode = !forceAscii && !isDumb && detectUnicode(env, os);
        return new TerminalProfile(os, color, unicode, ansiCursor, term.isEmpty() ? "unknown" : term);
    }

    private static OsType detectOs() {
        String name = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (name.contains("mac") || name.contains("darwin")) {
            return OsType.MAC;
        } else if (name.contains("win")) {
            return OsType.WINDOWS;
        } else if (name.contains("nux") || name.contains("nix") || name.contains("aix")) {
            return OsType.LINUX;
        }
        return OsType.OTHER;
    }

    private static boolean detectUnicode(Map<String, String> env, OsType os) {
        if (os == OsType.WINDOWS) {
            return env.containsKey("WT_SESSION")
                    || env.containsKey("ConEmuPID")
                    || env.getOrDefault("TERM_PROGRAM", "").equalsIgnoreCase("vscode");
        }
        String lcAll = safeLower(env.get("LC_ALL"));
        String lcCtype = safeLower(env.get("LC_CTYPE"));
        String lang = safeLower(env.get("LANG"));
        String combined = lcAll + " " + lcCtype + " " + lang;
        if (combined.contains("utf-8") || combined.contains("utf8")) {
            return true;
        }
        String charset = StandardCharsets.UTF_8.name();
        String prop = System.getProperty("stdout.encoding", System.getProperty("file.encoding", ""));
        return prop.equalsIgnoreCase(charset) && os == OsType.MAC;
    }

    private static String safeLower(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Queries the current terminal size (columns, rows).
     * Never throws; falls back to 80x24 if unavailable.
     */
    public int[] querySize() {
        // 1. Check POSIX stty size via /dev/tty
        if (os != OsType.WINDOWS) {
            int[] stty = parseSttySize();
            if (stty != null) {
                return stty;
            }
            int[] tput = parseTputSize();
            if (tput != null) {
                return tput;
            }
        } else {
            int[] win = parseWindowsSize();
            if (win != null) {
                return win;
            }
        }

        // 2. Check COLUMNS / LINES env variables
        int envCols = parsePositiveInt(System.getenv("COLUMNS"));
        int envRows = parsePositiveInt(System.getenv("LINES"));
        if (envCols > 0 && envRows > 0) {
            return new int[]{envCols, envRows};
        }

        // 3. Safe universal fallback
        return new int[]{80, 24};
    }

    private static int[] parseSttySize() {
        try {
            Process p = new ProcessBuilder("sh", "-c", "stty size </dev/tty")
                    .redirectErrorStream(true)
                    .start();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line = br.readLine();
                p.waitFor();
                if (line != null) {
                    String[] parts = line.trim().split("\\s+");
                    if (parts.length == 2) {
                        int rows = Integer.parseInt(parts[0]);
                        int cols = Integer.parseInt(parts[1]);
                        if (cols >= 20 && rows >= 10) {
                            return new int[]{cols, rows};
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static int[] parseTputSize() {
        try {
            Process p = new ProcessBuilder("sh", "-c", "echo $(tput cols) $(tput lines)")
                    .redirectErrorStream(true)
                    .start();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line = br.readLine();
                p.waitFor();
                if (line != null) {
                    String[] parts = line.trim().split("\\s+");
                    if (parts.length == 2) {
                        int cols = Integer.parseInt(parts[0]);
                        int rows = Integer.parseInt(parts[1]);
                        if (cols >= 20 && rows >= 10) {
                            return new int[]{cols, rows};
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static int[] parseWindowsSize() {
        try {
            Process p = new ProcessBuilder("powershell", "-NoProfile", "-Command",
                    "$h=$Host.UI.RawUI.WindowSize; Write-Output ($h.Width.ToString() + ' ' + $h.Height.ToString())")
                    .redirectErrorStream(true)
                    .start();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line = br.readLine();
                p.waitFor();
                if (line != null) {
                    String[] parts = line.trim().split("\\s+");
                    if (parts.length == 2) {
                        int cols = Integer.parseInt(parts[0]);
                        int rows = Integer.parseInt(parts[1]);
                        if (cols >= 20 && rows >= 10) {
                            return new int[]{cols, rows};
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static int parsePositiveInt(String val) {
        if (val == null || val.isBlank()) {
            return -1;
        }
        try {
            int n = Integer.parseInt(val.trim());
            return n > 0 ? n : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public String describe() {
        return "OS=" + os
                + ", TERM=" + termName
                + ", color=" + colorSupport
                + ", unicode=" + unicodeSupported
                + ", ansi=" + ansiCursorSupported;
    }
}
