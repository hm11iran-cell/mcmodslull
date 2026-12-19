package dev.pipboy.pixelated.page;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import dev.pipboy.pixelated.arcade.ArcadeGame;
import dev.pipboy.pixelated.arcade.ArcadeGames;
import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.gfx.UiSounds;
import dev.pipboy.pixelated.theme.Theme;
import dev.pipboy.pixelated.widget.Button;
import dev.pipboy.pixelated.widget.Widget;

/**
 * ARCADE tab: game cards (animated preview, icon, title, description, difficulty, best score, playtime,
 * PLAY and HOW TO PLAY buttons), an instructions view and the playing view with pause and game-over states.
 */
public final class ArcadePage extends Page {
    private enum State { MENU, INSTRUCTIONS, PLAYING }

    private static final int CARD_W = 146, CARD_H = 112, GAP = 6, CARD_COLUMNS = 3;

    private final ArcadeGame[] games = ArcadeGames.create();
    private final String[][] descLines;
    private final String[] bestText, timeText;
    private final Button[] playBtn, howBtn;
    private final Button pauseBtn, quitBtn, retryBtn, menuBtn, backBtn;
    private final java.util.List<Widget> menuWidgets = new java.util.ArrayList<>();
    private final java.util.List<Widget> playWidgets = new java.util.ArrayList<>();
    private final java.util.List<Widget> overWidgets = new java.util.ArrayList<>();
    private final java.util.List<Widget> instrWidgets = new java.util.ArrayList<>();

    private State state = State.MENU;
    private int selected;
    private ArcadeGame current;
    private boolean paused, newBest, committed;
    private long lastNs;
    private long acc;
    private double sessionSeconds;
    private int cardX0;

    public ArcadePage(Canvas measure) {
        int n = games.length;
        cardX0 = x + (w - (CARD_COLUMNS * CARD_W + (CARD_COLUMNS - 1) * GAP)) / 2;
        descLines = new String[n][];
        bestText = new String[n];
        timeText = new String[n];
        playBtn = new Button[n];
        howBtn = new Button[n];
        for (int i = 0; i < n; i++) {
            final int idx = i;
            int cx = cardX0 + (i % CARD_COLUMNS) * (CARD_W + GAP);
            int cy = y + 18 + (i / CARD_COLUMNS) * (CARD_H + GAP);
            descLines[i] = measure.wrap(games[i].description, CARD_W - 16, 2);
            playBtn[i] = new Button(cx + 6, cy + 91, 64, 16, "PLAY", () -> startGame(idx)).icon(Icon.PLAY);
            howBtn[i] = new Button(cx + 76, cy + 91, 64, 16, "HOW", () -> showInstructions(idx));
            menuWidgets.add(playBtn[i]);
            menuWidgets.add(howBtn[i]);
        }
        int rx = x + 10 + ArcadeGame.W + 12;
        pauseBtn = new Button(rx, y + 190, 140, 16, "PAUSE", () -> paused = !paused).keycap("P");
        quitBtn = new Button(rx, y + 210, 140, 16, "QUIT TO MENU", this::quitToMenu).keycap("Esc");
        playWidgets.add(pauseBtn); playWidgets.add(quitBtn);
        retryBtn = new Button(x + 10 + 40, y + 14 + 130, 90, 16, "RETRY", () -> startGame(selected)).keycap("Enter");
        menuBtn = new Button(x + 10 + 150, y + 14 + 130, 90, 16, "MENU", this::quitToMenu);
        overWidgets.add(retryBtn); overWidgets.add(menuBtn);
        backBtn = new Button(x + w / 2 - 40, y + 236, 80, 16, "BACK", () -> state = State.MENU).keycap("Esc");
        instrWidgets.add(backBtn);
        refreshStats();
    }

    private void refreshStats() {
        PipConfig cfg = PipConfig.get();
        for (int i = 0; i < games.length; i++) {
            Integer b = cfg.arcadeBest.get(games[i].id);
            bestText[i] = b == null ? "---" : Integer.toString(b);
            long s = cfg.arcadeSeconds.getOrDefault(games[i].id, 0L);
            timeText[i] = s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60) : String.format("%02d:%02d", s / 60, s % 60);
        }
    }

    @Override public void onShow() { if (state == State.PLAYING) paused = true; refreshStats(); }

    /** Jump straight to a game (used by global search). */
    public void select(int index) { if (index >= 0 && index < games.length) selected = index; }
    public int gameCount() { return games.length; }
    public String gameName(int i) { return games[i].name; }

    private void startGame(int i) {
        selected = i; current = games[i]; current.reset();
        current.left = current.right = current.up = current.down = false;
        state = State.PLAYING; paused = false; newBest = false; committed = false;
        lastNs = System.nanoTime(); acc = 0; sessionSeconds = 0;
        UiSounds.blip2();
    }

    private void showInstructions(int i) { selected = i; state = State.INSTRUCTIONS; }

    private void commit() {
        if (committed || current == null) return;
        committed = true;
        PipConfig cfg = PipConfig.get();
        long secs = Math.round(sessionSeconds);
        if (secs > 0) cfg.arcadeSeconds.merge(current.id, secs, Long::sum);
        Integer best = cfg.arcadeBest.get(current.id);
        if (current.score() > 0 && (best == null || current.score() > best)) { cfg.arcadeBest.put(current.id, current.score()); newBest = true; }
        PipConfig.markDirty();
        refreshStats();
    }

    private void quitToMenu() { commit(); state = State.MENU; current = null; }

    @Override public boolean consumesEscape() { return state != State.MENU; }
    @Override public boolean capturesKeys() { return state == State.PLAYING; }

    // ------------------------------------------------------------------ render
    @Override public void render(Canvas c, int mx, int my) {
        switch (state) {
            case MENU -> renderMenu(c, mx, my);
            case INSTRUCTIONS -> renderInstructions(c, mx, my);
            case PLAYING -> renderPlaying(c, mx, my);
        }
    }

    private void renderMenu(Canvas c, int mx, int my) {
        c.text("[ ARCADE ]  " + games.length + " GAMES INSTALLED", x + 4, y + 2, Theme.C3);
        long ms = System.currentTimeMillis();
        for (int i = 0; i < games.length; i++) {
            ArcadeGame g = games[i];
            int cx = cardX0 + (i % CARD_COLUMNS) * (CARD_W + GAP);
            int cy = y + 18 + (i / CARD_COLUMNS) * (CARD_H + GAP);
            boolean sel = i == selected;
            PixelFrame.panel(c, cx, cy, CARD_W, CARD_H, sel);
            if (sel) PixelFrame.selectionBrackets(c, cx + 2, cy + 2, CARD_W - 4, CARD_H - 4, Theme.HI);
            c.icon(g.icon, cx + 6, cy + 7, Theme.HI);
            String cardName = g.name.length() > 19 ? g.name.substring(0, 19) : g.name;
            c.text(cardName, cx + 18, cy + 8, sel ? Theme.HI : Theme.C3);
            PixelFrame.slice9(c, cx + 6, cy + 21, CARD_W - 12, 31, Theme.BG, Theme.C1);
            g.preview(c, cx + 8, cy + 23, CARD_W - 16, 27, ms);
            for (int l = 0; l < descLines[i].length; l++) c.text(descLines[i][l], cx + 6, cy + 55 + l * 9, Theme.C2);
            c.text("BEST " + bestText[i], cx + 6, cy + 74, Theme.HI);
            c.text("DIFF " + g.difficulty + "/3  TIME " + timeText[i], cx + 6, cy + 83, Theme.C2);
        }
        for (int i = 0; i < menuWidgets.size(); i++) menuWidgets.get(i).render(c, mx, my);
        c.text("ARROWS SELECT  ENTER PLAY  I INSTRUCTIONS  P PAUSE", x + 4, y + PH - 10, Theme.C1);
    }

    private void renderInstructions(Canvas c, int mx, int my) {
        ArcadeGame g = games[selected];
        PixelFrame.panel(c, x + 60, y + 20, w - 120, 240, true);
        c.icon2x(g.icon, x + 76, y + 34, Theme.HI);
        c.text("HOW TO PLAY: " + g.name, x + 100, y + 38, Theme.HI);
        for (int i = 0; i < g.howTo.length; i++) c.text("> " + g.howTo[i], x + 76, y + 70 + i * 14, Theme.C3);
        c.text("PAUSE: P    QUIT TO MENU: ESC", x + 76, y + 70 + g.howTo.length * 14 + 10, Theme.C2);
        for (int i = 0; i < instrWidgets.size(); i++) instrWidgets.get(i).render(c, mx, my);
    }

    private void renderPlaying(Canvas c, int mx, int my) {
        ArcadeGame g = current;
        long nowNs = System.nanoTime();
        long dt = Math.min(100_000_000L, nowNs - lastNs);
        lastNs = nowNs;
        if (!paused && !g.isOver()) {
            sessionSeconds += dt / 1e9;
            acc += dt;
            long stepNs = g.stepMs() * 1_000_000L;
            int guard = 0;
            while (acc >= stepNs && guard++ < 6 && !g.isOver()) { g.step(); acc -= stepNs; stepNs = g.stepMs() * 1_000_000L; }
        }
        // Some games finish from a key event rather than a fixed simulation step.
        // Consume sound and persistence signals even when the game is already over.
        if (g.sfxBlip) { g.sfxBlip = false; UiSounds.blip(); }
        if (g.sfxBlip2) { g.sfxBlip2 = false; UiSounds.blip2(); }
        if (g.sfxOver) { g.sfxOver = false; UiSounds.gameOver(); commit(); }
        int fx = x + 10, fy = y + 14;
        c.text("[ " + g.name + " ]", fx, y + 2, Theme.C3);
        g.render(c, fx, fy, System.currentTimeMillis());
        int rx = fx + ArcadeGame.W + 12;
        PixelFrame.panel(c, rx, fy, 140, 166, true);
        c.text("SCORE", rx + 8, fy + 10, Theme.C2);
        c.textScaled(Integer.toString(g.score()), rx + 8, fy + 22, Theme.HI, 2);
        Integer best = PipConfig.get().arcadeBest.get(g.id);
        c.text("BEST  " + (best == null ? "---" : best.toString()), rx + 8, fy + 48, Theme.C3);
        long s = Math.round(sessionSeconds);
        c.text(String.format("TIME  %02d:%02d", s / 60, s % 60), rx + 8, fy + 62, Theme.C3);
        if (g.lives() > 1 || g.id.equals("block_breakers")) {
            c.text("LIVES", rx + 8, fy + 78, Theme.C2);
            for (int i = 0; i < g.lives(); i++) c.icon(Icon.HEART, rx + 8 + i * 10, fy + 90, Theme.WARN);
        }
        c.text(paused ? "PAUSED" : "RUNNING", rx + 8, fy + 150, paused ? Theme.AMBER_CAUTION : Theme.C2);
        pauseBtn.label = paused ? "RESUME" : "PAUSE";
        for (int i = 0; i < playWidgets.size(); i++) playWidgets.get(i).render(c, mx, my);

        if (paused && !g.isOver()) {
            PixelFrame.panel(c, fx + 54, fy + 84, 180, 40, true);
            c.textCentered("PAUSED - PRESS P", fx + ArcadeGame.W / 2, fy + 100, Theme.HI);
        }
        if (g.isOver()) {
            PixelFrame.panel(c, fx + 30, fy + 50, 228, 112, true);
            c.textCentered("GAME OVER", fx + ArcadeGame.W / 2, fy + 62, Theme.WARN);
            c.textCentered("SCORE " + g.score(), fx + ArcadeGame.W / 2, fy + 80, Theme.HI);
            if (newBest) c.textCentered("NEW BEST!", fx + ArcadeGame.W / 2, fy + 94, Theme.AMBER_CAUTION);
            for (int i = 0; i < overWidgets.size(); i++) overWidgets.get(i).render(c, mx, my);
        }
    }

    // ------------------------------------------------------------------ input
    private java.util.List<Widget> activeWidgets() {
        return switch (state) {
            case MENU -> menuWidgets;
            case INSTRUCTIONS -> instrWidgets;
            case PLAYING -> (current != null && current.isOver()) ? overWidgets : playWidgets;
        };
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        if (state == State.MENU && b == 0) {
            for (int i = 0; i < games.length; i++) {
                int cx = cardX0 + (i % CARD_COLUMNS) * (CARD_W + GAP);
                int cy = y + 18 + (i / CARD_COLUMNS) * (CARD_H + GAP);
                if (mx >= cx && mx < cx + CARD_W && my >= cy && my < cy + CARD_H) { selected = i; break; }
            }
        }
        java.util.List<Widget> ws = activeWidgets();
        for (int i = ws.size() - 1; i >= 0; i--) if (ws.get(i).mouseClicked(mx, my, b)) return true;
        return false;
    }

    @Override public boolean mouseReleased(int mx, int my, int b) {
        java.util.List<Widget> ws = activeWidgets();
        boolean any = false;
        for (int i = 0; i < ws.size(); i++) any |= ws.get(i).mouseReleased(mx, my, b);
        return any;
    }

    @Override public boolean keyPressed(int key) {
        switch (state) {
            case MENU -> {
                if (key == InputConstants.KEY_LEFT) { selected = (selected + games.length - 1) % games.length; UiSounds.click(); return true; }
                if (key == InputConstants.KEY_RIGHT) { selected = (selected + 1) % games.length; UiSounds.click(); return true; }
                if (key == InputConstants.KEY_UP) { selected = Math.max(0, selected - CARD_COLUMNS); UiSounds.click(); return true; }
                if (key == InputConstants.KEY_DOWN) { selected = Math.min(games.length - 1, selected + CARD_COLUMNS); UiSounds.click(); return true; }
                if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { startGame(selected); return true; }
                if (key == InputConstants.KEY_I) { showInstructions(selected); return true; }
            }
            case INSTRUCTIONS -> {
                if (key == InputConstants.KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == InputConstants.KEY_BACKSPACE) { state = State.MENU; return true; }
            }
            case PLAYING -> {
                if (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_BACKSPACE) { quitToMenu(); return true; }
                if (current.isOver()) {
                    if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == InputConstants.KEY_R) startGame(selected);
                    else if (key == InputConstants.KEY_P) current.onKey(key);
                    return true;
                }
                if (key == InputConstants.KEY_P) { paused = !paused; UiSounds.click(); return true; }
                if (paused) return true;
                if (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_A) current.left = true;
                if (key == InputConstants.KEY_RIGHT || key == InputConstants.KEY_D) current.right = true;
                if (key == InputConstants.KEY_UP || key == InputConstants.KEY_W) current.up = true;
                if (key == InputConstants.KEY_DOWN || key == InputConstants.KEY_S) current.down = true;
                current.onKey(key);
                return true;
            }
        }
        return false;
    }

    @Override public boolean keyReleased(int key) {
        if (state != State.PLAYING || current == null) return false;
        if (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_A) current.left = false;
        if (key == InputConstants.KEY_RIGHT || key == InputConstants.KEY_D) current.right = false;
        if (key == InputConstants.KEY_UP || key == InputConstants.KEY_W) current.up = false;
        if (key == InputConstants.KEY_DOWN || key == InputConstants.KEY_S) current.down = false;
        return true;
    }

    /** Called when the screen closes so playtime is not lost. */
    public void onClose() { if (state == State.PLAYING) commit(); }
}
