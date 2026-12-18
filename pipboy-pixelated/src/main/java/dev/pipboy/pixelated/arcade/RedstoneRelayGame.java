package dev.pipboy.pixelated.arcade;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.theme.Theme;

/** REDSTONE RELAY: grid-based circuit routing puzzle with a 40-board progression. */
public final class RedstoneRelayGame extends ArcadeGame {
    private static final int COLS = 8, ROWS = 6, CELL = 26, GX = 20, GY = 34, N = COLS * ROWS;
    private static final byte EMPTY = 0, WIRE = 1, REPEATER = 2, INVERTER = 3, SPLITTER = 4, BRIDGE = 5, DELAY = 6, BUTTON = 7, LEVER = 8, LAMP = 9, SOURCE = 10;
    private final byte[] tiles = new byte[N], ports = new byte[N], powered = new byte[N], undo = new byte[N], redo = new byte[N], undoPorts = new byte[N], redoPorts = new byte[N];
    private final int[] queue = new int[N];
    private int cursorX, cursorY, level, moves, hints, stars, tick;
    private boolean testing, solved, hasUndo, hasRedo, sandbox;

    public RedstoneRelayGame() {
        super("redstone_relay", "REDSTONE RELAY", "Route a signal through a circuit grid to activate the receiver.", 2, Icon.LEVER_ON,
            "ARROWS move the cursor. SPACE cycles a tile type; R rotates the selected tile.",
            "ENTER tests the circuit. ESC returns to the arcade menu.",
            "Signals travel through connected sides; each tile has a different role.",
            "U undo, Y redo, H hint. Complete all 40 generated challenge boards.");
        reset();
    }

    @Override public void reset() { score = 0; over = false; lives = 1; level = 1; moves = 0; hints = 3; stars = 0; sandbox = false; loadLevel(0); }

    private void loadLevel(int idx) {
        java.util.Arrays.fill(tiles, EMPTY);
        java.util.Arrays.fill(ports, (byte) 0);
        java.util.Arrays.fill(powered, (byte) 0);
        cursorY = 2; moves = 0; solved = false; testing = false; hasUndo = hasRedo = false;
        tiles[index(0, 2)] = SOURCE; ports[index(0, 2)] = (byte) 2;
        tiles[index(7, 2)] = LAMP; ports[index(7, 2)] = (byte) 8;
        int preplaced = 1 + (idx % 5);
        int start = (idx * 3) % 6;
        for (int k = 0; k < preplaced; k++) {
            int px = 1 + ((start + k * 2) % 6);
            place(px, 2, WIRE, 10);
        }
        cursorX = 1;
        while (cursorX < 7 && tiles[index(cursorX, 2)] != EMPTY) cursorX++;
        simulate();
    }

    private int index(int x, int y) { return y * COLS + x; }
    private void place(int x, int y, byte type, int mask) { tiles[index(x, y)] = type; ports[index(x, y)] = (byte) mask; }

    @Override public int stepMs() { return 50; }
    @Override public void step() { tick++; if (testing && !solved) simulate(); }

    @Override public void onKey(int key) {
        if (over) { if (key == InputConstants.KEY_R) reset(); return; }
        if (solved) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                if (level >= 40) { over = true; score += 500; sfxOver = true; }
                else { level++; loadLevel(level - 1); }
            }
            return;
        }
        if (isLeft(key)) cursorX = Math.max(0, cursorX - 1);
        else if (isRight(key)) cursorX = Math.min(COLS - 1, cursorX + 1);
        else if (isUp(key)) cursorY = Math.max(0, cursorY - 1);
        else if (isDown(key)) cursorY = Math.min(ROWS - 1, cursorY + 1);
        else if (key == InputConstants.KEY_R) rotate();
        else if (key == InputConstants.KEY_SPACE) cycleTile();
        else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { testing = !testing; simulate(); }
        else if (key == InputConstants.KEY_U) undo();
        else if (key == InputConstants.KEY_Y) redo();
        else if (key == InputConstants.KEY_H) hint();
    }

    private void snapshot(byte[] target, byte[] targetPorts) { System.arraycopy(tiles, 0, target, 0, N); System.arraycopy(ports, 0, targetPorts, 0, N); }
    private void remember() { snapshot(undo, undoPorts); hasUndo = true; hasRedo = false; }
    private void cycleTile() {
        int idx = index(cursorX, cursorY);
        if (tiles[idx] == SOURCE || tiles[idx] == LAMP) return;
        remember();
        tiles[idx] = (byte) ((tiles[idx] + 1) % 9);
        ports[idx] = defaultPorts(tiles[idx]);
        moves++;
        simulate();
    }
    private byte defaultPorts(byte t) {
        return switch (t) {
            case WIRE, REPEATER, INVERTER, DELAY, BUTTON, LEVER -> (byte) 10;
            case SPLITTER, BRIDGE -> (byte) 15;
            default -> 0;
        };
    }
    private void rotate() {
        int idx = index(cursorX, cursorY);
        if (tiles[idx] == SOURCE || tiles[idx] == LAMP || tiles[idx] == EMPTY) return;
        remember();
        int p = ports[idx] & 15;
        ports[idx] = (byte) (((p << 1) | (p >>> 3)) & 15);
        moves++;
        simulate();
    }
    private void undo() {
        if (!hasUndo) return;
        snapshot(redo, redoPorts); hasRedo = true;
        System.arraycopy(undo, 0, tiles, 0, N);
        System.arraycopy(undoPorts, 0, ports, 0, N);
        hasUndo = false; moves = Math.max(0, moves - 1); simulate();
    }
    private void redo() {
        if (!hasRedo) return;
        snapshot(undo, undoPorts); hasUndo = true;
        System.arraycopy(redo, 0, tiles, 0, N);
        System.arraycopy(redoPorts, 0, ports, 0, N);
        hasRedo = false; moves++; simulate();
    }
    private void hint() {
        if (hints <= 0) return;
        hints--; score = Math.max(0, score - 5);
        cursorY = 2; cursorX = 1;
        while (cursorX < 7 && tiles[index(cursorX, cursorY)] != EMPTY) cursorX++;
    }

    private void simulate() {
        java.util.Arrays.fill(powered, (byte) 0);
        int head = 0, tail = 0;
        int source = index(0, 2);
        queue[tail++] = source;
        powered[source] = 1;
        while (head < tail) {
            int idx = queue[head++];
            int cx = idx % COLS, cy = idx / COLS;
            int mask = ports[idx] & 15;
            if (tiles[idx] == INVERTER) mask = ((mask & 3) << 2) | ((mask & 12) >> 2);
            if (tiles[idx] == REPEATER && (tick / 6) % 2 != 0) continue;
            for (int d = 0; d < 4; d++) {
                int bit = 1 << d;
                if ((mask & bit) == 0) continue;
                int nx = cx + (d == 1 ? 1 : d == 3 ? -1 : 0);
                int ny = cy + (d == 2 ? 1 : d == 0 ? -1 : 0);
                if (nx < 0 || nx >= COLS || ny < 0 || ny >= ROWS) continue;
                int ni = index(nx, ny), back = 1 << ((d + 2) & 3);
                if (tiles[ni] == EMPTY || (ports[ni] & back) == 0 || powered[ni] != 0) continue;
                powered[ni] = 1;
                if (tail < N) queue[tail++] = ni;
            }
        }
        if (!solved && powered[index(7, 2)] != 0) {
            solved = true; testing = false;
            stars = moves <= 2 ? 3 : moves <= 4 ? 2 : 1;
            score += stars * 50 + hints * 5;
            sfxBlip2 = true;
        }
    }

    @Override public void render(Canvas c, int x, int y, long ms) {
        c.fill(x, y, W, H, Theme.BG);
        c.text("WORLD " + ((level - 1) / 10 + 1) + " / CIRCUIT " + level + "/40", x + 8, y + 6, Theme.C3);
        c.text("MOVES " + moves + "   HINTS " + hints, x + 168, y + 6, Theme.C2);
        for (int gy = 0; gy < ROWS; gy++) for (int gx = 0; gx < COLS; gx++) {
            int i = index(gx, gy), xx = x + GX + gx * CELL, yy = y + GY + gy * CELL;
            c.fill(xx, yy, CELL - 2, CELL - 2, i == index(cursorX, cursorY) ? Theme.C0 : Theme.BG);
            c.outline(xx, yy, CELL - 2, CELL - 2, i == index(cursorX, cursorY) ? Theme.HI : Theme.C1);
            byte t = tiles[i]; int col = powered[i] != 0 ? Theme.HI : Theme.C2;
            switch (t) {
                case SOURCE -> { c.fill(xx + 8, yy + 8, 8, 8, Theme.C3); c.text("S", xx + 10, yy + 8, Theme.BG); }
                case LAMP -> { c.outline(xx + 6, yy + 6, 12, 12, col); c.fill(xx + 9, yy + 9, 6, 6, powered[i] != 0 ? Theme.AMBER_CAUTION : Theme.C0); }
                case WIRE -> drawPorts(c, xx, yy, ports[i], col);
                case REPEATER -> { drawPorts(c, xx, yy, ports[i], col); c.fill(xx + 9, yy + 9, 5, 5, Theme.AMBER_CAUTION); }
                case INVERTER -> { drawPorts(c, xx, yy, ports[i], col); c.text("!", xx + 9, yy + 7, Theme.WARN); }
                case SPLITTER -> { drawPorts(c, xx, yy, ports[i], col); c.fill(xx + 9, yy + 9, 4, 4, Theme.HI); }
                case BRIDGE -> { drawPorts(c, xx, yy, 15, col); c.fill(xx + 4, yy + 11, 16, 3, Theme.C0); }
                case DELAY -> { drawPorts(c, xx, yy, ports[i], col); c.fill(xx + 10, yy + 8, 3, 8, Theme.AMBER_CAUTION); }
                case BUTTON -> { c.outline(xx + 7, yy + 7, 10, 10, col); c.fill(xx + 10, yy + 10, 4, 4, Theme.C3); }
                case LEVER -> { c.fill(xx + 8, yy + 12, 10, 3, col); c.vline(xx + 12, yy + 6, 7, Theme.HI); }
                default -> {}
            }
        }
        c.text("ARROWS MOVE  SPACE TILE  R ROTATE  ENTER TEST  U/Y UNDO/REDO", x + 8, y + H - 22, Theme.C1);
        if (solved) c.text(level >= 40 ? "ALL BOARDS COMPLETE!  ENTER FINISH" : "SIGNAL CONNECTED!  " + stars + " STARS  ENTER NEXT", x + 38, y + H - 9, Theme.HI);
        else if (testing) c.text("SIMULATING SIGNAL...", x + 148, y + H - 9, Theme.AMBER_CAUTION);
        c.outline(x, y, W, H, Theme.C1);
    }

    private void drawPorts(Canvas c, int x, int y, int p, int color) {
        int cx = x + 12, cy = y + 12;
        if ((p & 1) != 0) c.fill(cx - 2, y + 3, 3, 9, color);
        if ((p & 2) != 0) c.fill(cx + 2, cy - 1, 8, 3, color);
        if ((p & 4) != 0) c.fill(cx - 1, cy + 2, 3, 8, color);
        if ((p & 8) != 0) c.fill(x + 3, cy - 1, 8, 3, color);
        c.fill(cx - 2, cy - 2, 5, 5, color);
    }

    @Override public void preview(Canvas c, int x, int y, int w, int h, long ms) {
        c.fill(x, y, w, h, Theme.BG);
        for (int row = 0; row < 3; row++) for (int col = 0; col < 8; col++) {
            int xx = x + 5 + col * (w - 10) / 8, yy = y + 5 + row * (h - 10) / 3;
            c.fill(xx, yy, 4, 4, ((col + row + (int) (ms / 250)) & 1) == 0 ? Theme.C3 : Theme.C1);
        }
        c.hline(x + 8, y + h / 2, w - 16, Theme.HI);
    }
}