# Snakebyte Terminal

A professional, zero-dependency terminal Snake game built in pure Java 21. Designed to render cleanly and play smoothly across **all terminals** (macOS Terminal, iTerm2, Warp, Ghostty, Linux bash/zsh/tmux/screen, VS Code integrated terminal, Windows Terminal, and plain/dumb ASCII terminals).

## Features

- **Cross-terminal compatibility**
  - Auto-detects color depth (`TRUE_COLOR` 24-bit → `ANSI_256` → `ANSI_16` → `NONE`), respecting `NO_COLOR` and `TERM=dumb`
  - Auto-detects Unicode box-drawing support with seamless pure ASCII fallback (`--ascii` or press `G` in-game)
  - Flicker-free alternate screen rendering with guaranteed cursor/terminal restoration on exit (including shutdown hooks)
  - Dynamic board sizing and live resize detection
- **Game modes**: `Classic`, `Wrap` (pass through edges), and `Obstacles` (procedurally placed rocks with a safe starting runway)
- **4 Difficulty tiers**: `Easy`, `Normal`, `Hard`, `Insane`
- **4 Color themes**: `Emerald`, `Cyberpunk`, `Amber`, `Mono` (switch anytime with `T`)
- **Modern gameplay**:
  - Buffered input queue for crisp rapid turns (prevents missed inputs and accidental 180° self-reversals)
  - Timed bonus foods: **Golden** (+35 pts, +2 growth), **Calm** (temporary slow motion), **Surge** (temporary speed rush)
  - Streak combo multiplier & progressive level speed-up
  - Persistent high scores per mode & difficulty (`~/.snakebyte/scores.properties`)

## Quick Start

### Build & Run (no Maven required)

```bash
chmod +x build.sh run.sh
./build.sh
./run.sh
```

Or run the packaged JAR directly anywhere Java 21+ is installed:

```bash
java -jar snakebyte.jar
```

### Run Diagnostics

Check what your terminal reports (OS, color depth, Unicode support, size):

```bash
java -jar snakebyte.jar --check
```

## CLI Options

| Flag | Description |
| :--- | :--- |
| `--mode <classic\|wrap\|obstacles>` | Starting game mode (default: `classic`) |
| `--difficulty <easy\|normal\|hard\|insane>` | Starting difficulty (default: `normal`) |
| `--theme <emerald\|cyberpunk\|amber\|mono>` | Color theme (default: `emerald`) |
| `--size <WxH>` | Force a fixed board size (e.g. `28x18`) |
| `--ascii` | Force pure ASCII glyphs (no Unicode) |
| `--no-color` | Disable ANSI colors |
| `--check` | Print detected terminal capabilities and exit |
| `-h`, `--help` | Show help message |

## Controls

| Action | Keys |
| :--- | :--- |
| Move | Arrow Keys, `WASD`, or `HJKL` (Vim) |
| Start / Resume | `Enter` / `Space` / `P` |
| Pause | `P` / `Space` / `Esc` |
| Restart | `R` |
| Mode / Menu | `M` (cycles mode on menu, returns to menu in-game) |
| Difficulty | `F` or `1`–`4` (on menu) |
| Cycle Theme | `T` |
| Toggle Unicode / ASCII | `G` |
| Quit | `Q` / `Ctrl+C` |

## Testing

```bash
java -cp out/classes:out/test-classes com.snakebyte.SnakeEngineTest
```
