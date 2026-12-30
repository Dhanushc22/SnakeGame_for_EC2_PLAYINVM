package com.snakebyte.terminal;

import com.snakebyte.terminal.TerminalProfile.OsType;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Manages raw terminal mode, alternate screen buffer, cursor visibility,
 * non-blocking input polling, and guaranteed restoration on exit.
 */
public final class TerminalController implements AutoCloseable {
    private static final String ENTER_ALT_SCREEN = "\033[?1049h";
    private static final String EXIT_ALT_SCREEN = "\033[?1049l";
    private static final String HIDE_CURSOR = "\033[?25l";
    private static final String SHOW_CURSOR = "\033[?25h";
    private static final String CLEAR_SCREEN = "\033[2J\033[H";
    private static final String RESET_SGR = "\033[0m";

    private final TerminalProfile profile;
    private final InputDecoder decoder = new InputDecoder();
    private final InputStream in;
    private final OutputStream out;
    private final byte[] readBuffer = new byte[64];

    private String originalSttyState;
    private boolean entered;
    private boolean closed;
    private Thread shutdownHook;

    public TerminalController(TerminalProfile profile) {
        this.profile = profile;
        this.in = System.in;
        this.out = System.out;
    }

    public void enter() {
        if (entered) {
            return;
        }
        entered = true;

        shutdownHook = new Thread(this::restoreQuietly, "snakebyte-terminal-restore");
        Runtime.getRuntime().addShutdownHook(shutdownHook);

        if (profile.os() != OsType.WINDOWS) {
            enablePosixRawMode();
        }

        if (profile.ansiCursorSupported()) {
            writeRaw(ENTER_ALT_SCREEN + HIDE_CURSOR + CLEAR_SCREEN);
        }
    }

    public List<InputEvent> pollInput() {
        try {
            int available = in.available();
            if (available > 0) {
                int toRead = Math.min(available, readBuffer.length);
                int read = in.read(readBuffer, 0, toRead);
                if (read > 0) {
                    return decoder.feed(readBuffer, read);
                }
            }
        } catch (IOException ignored) {
        }
        InputEvent pending = decoder.flushPendingEscape();
        return pending != null ? List.of(pending) : List.of();
    }

    public void renderFrame(String frame) {
        writeRaw(frame);
    }

    public void clearScreen() {
        if (profile.ansiCursorSupported()) {
            writeRaw(CLEAR_SCREEN);
        }
    }

    public void writeRaw(String content) {
        try {
            out.write(content.getBytes(StandardCharsets.UTF_8));
            out.flush();
        } catch (IOException ignored) {
        }
    }

    private void enablePosixRawMode() {
        try {
            originalSttyState = runSttyCommand("stty -g </dev/tty");
            runSttyCommand("stty -echo -icanon min 0 time 0 -isig </dev/tty");
        } catch (Exception ignored) {
            originalSttyState = null;
        }
    }

    private void restorePosixMode() {
        if (originalSttyState != null && !originalSttyState.isBlank()) {
            try {
                runSttyCommand("stty " + originalSttyState.trim() + " </dev/tty");
            } catch (Exception ignored) {
            }
            originalSttyState = null;
        }
    }

    private static String runSttyCommand(String cmd) throws IOException, InterruptedException {
        Process p = new ProcessBuilder("sh", "-c", cmd)
                .redirectErrorStream(true)
                .start();
        String output;
        try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            output = br.readLine();
        }
        p.waitFor();
        return output;
    }

    private void restoreQuietly() {
        if (closed) {
            return;
        }
        closed = true;
        if (profile.ansiCursorSupported()) {
            writeRaw(RESET_SGR + SHOW_CURSOR + EXIT_ALT_SCREEN);
        } else {
            writeRaw("\n");
        }
        if (profile.os() != OsType.WINDOWS) {
            restorePosixMode();
        }
    }

    @Override
    public void close() {
        restoreQuietly();
        if (shutdownHook != null) {
            try {
                Runtime.getRuntime().removeShutdownHook(shutdownHook);
            } catch (IllegalStateException ignored) {
                // JVM already shutting down
            }
            shutdownHook = null;
        }
    }
}
