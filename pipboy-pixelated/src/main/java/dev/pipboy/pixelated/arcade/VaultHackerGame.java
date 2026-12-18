package dev.pipboy.pixelated.arcade;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.theme.Theme;

import java.time.LocalDate;
import java.util.Random;

/** VAULT HACKER: original word deduction puzzle with attempts, bracket bonus, daily seed and gauntlet mode. */
public final class VaultHackerGame extends ArcadeGame {
    private static final String[] WORDS = {
        "CRAFT", "ANVIL", "EMBER", "QUARTZ", "CAVES", "STONE", "TOOLS", "WATER", "LIGHT", "CHEST",
        "WHEAT", "FLINT", "MOSSY", "SPARK", "RIVER", "FROST", "ENDER", "VAULT", "TORCH", "BRICK",
        "SPORE", "SHEAR", "GLOWY", "CREEPER", "PICKAXE", "REDSTONE", "LANTERN"
    };
    private static final String SYMBOLS = "!@#$%^&*()+={}[]<>?/\\|~";
    private final Random random = new Random();
    private final String[] candidates = new String[12];
    private final int[] likeness = new int[12];
    private int count, selected, attempts, puzzle, mode, gauntletWins;
    private long startedMs, lockoutUntil;
    private String password;
    private boolean solved, bracketUsed, daily, hard;

    public VaultHackerGame() {
        super("vault_hacker", "VAULT HACKER", "Break the terminal password using positional likeness and limited attempts.", 2, Icon.LOCK,
            "UP/DOWN select a candidate. ENTER submits it.",
            "Likeness counts letters in the correct positions.",
            "Press B to use a one-time bracket bonus.",
            "Press D for Daily or G for a five-puzzle Gauntlet.");
        reset();
    }

    @Override public void reset() {
        score = 0; over = false; lives = 1; mode = 0; gauntletWins = 0;
        daily = false; hard = false; puzzle = 0; startPuzzle(false);
    }

    private void startPuzzle(boolean sameDay) {
        solved = false; bracketUsed = false; attempts = hard ? 5 : 4; selected = 0; count = hard ? 10 : 8;
        random.setSeed(sameDay ? LocalDate.now().toEpochDay() * 7919L + puzzle * 104729L
            : System.nanoTime() ^ System.currentTimeMillis());
        int len = hard ? 7 : 5;
        String[] pool = new String[WORDS.length];
        int pc = 0;
        for (String word : WORDS) if (word.length() == len) pool[pc++] = word;
        if (pc == 0) { len = 5; for (String word : WORDS) if (word.length() == len) pool[pc++] = word; }
        password = pool[random.nextInt(pc)];
        boolean chosen = false;
        for (int i = 0; i < count; i++) {
            String candidate;
            do { candidate = pool[random.nextInt(pc)]; } while (candidate.equals(password) && chosen);
            if (candidate.equals(password)) chosen = true;
            candidates[i] = candidate;
            likeness[i] = -1;
        }
        if (!chosen) candidates[random.nextInt(count)] = password;
        startedMs = System.currentTimeMillis();
        lockoutUntil = 0;
    }

    private void startDaily() { mode = 0; daily = true; hard = false; puzzle = 0; startPuzzle(true); }
    private void startGauntlet() { mode = 1; daily = false; hard = true; puzzle = 0; gauntletWins = 0; score = 0; startPuzzle(false); }

    @Override public int stepMs() { return 100; }
    @Override public void step() {
        if (over || solved) return;
        if (hard && System.currentTimeMillis() - startedMs >= 90_000L) {
            lockoutUntil = System.currentTimeMillis() + 500;
            over = true;
            sfxOver = true;
        }
    }

    @Override public void onKey(int key) {
        if (over) { if (key == InputConstants.KEY_R || key == GLFW.GLFW_KEY_ENTER) reset(); return; }
        if (solved) { if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == InputConstants.KEY_SPACE) nextPuzzle(); return; }
        if (isUp(key)) selected = Math.max(0, selected - 1);
        else if (isDown(key)) selected = Math.min(count - 1, selected + 1);
        else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == InputConstants.KEY_SPACE) submit();
        else if (key == InputConstants.KEY_D) startDaily();
        else if (key == InputConstants.KEY_G) startGauntlet();
        else if (key == InputConstants.KEY_H) hard = !hard;
        else if (key == InputConstants.KEY_B) useBracket();
    }

    private void submit() {
        String guess = candidates[selected];
        if (guess == null || guess.isEmpty() || guess.equals("-----")) return;
        int same = 0;
        for (int i = 0; i < password.length(); i++) if (password.charAt(i) == guess.charAt(i)) same++;
        likeness[selected] = same;
        if (guess.equals(password)) {
            solved = true;
            score += 100 + attempts * 15 + Math.max(0, 90 - (int) ((System.currentTimeMillis() - startedMs) / 1000));
            sfxBlip2 = true;
        } else {
            attempts--;
            sfxBlip = true;
            if (attempts <= 0) { lockoutUntil = System.currentTimeMillis() + 1400; over = true; sfxOver = true; }
        }
    }

    private void useBracket() {
        if (bracketUsed) return;
        bracketUsed = true;
        int wrong = -1;
        for (int i = 0; i < count; i++) if (!candidates[i].equals(password) && likeness[i] < 0) { wrong = i; break; }
        if (wrong >= 0 && random.nextBoolean()) { candidates[wrong] = "-----"; likeness[wrong] = -2; }
        else attempts = Math.min(hard ? 5 : 4, attempts + 1);
        sfxBlip2 = true;
    }

    private void nextPuzzle() {
        if (mode == 1) {
            gauntletWins++;
            puzzle++;
            if (gauntletWins >= 5) { score += 250; over = true; sfxOver = true; return; }
            startPuzzle(false);
        } else if (daily) { over = true; sfxOver = true; }
        else { puzzle++; startPuzzle(false); }
    }

    @Override public void render(Canvas c, int x, int y, long ms) {
        c.fill(x, y, W, H, Theme.BG);
        c.text("SECURITY TERMINAL // LEVEL " + (hard ? "HARD" : "STANDARD"), x + 10, y + 8, Theme.C3);
        c.hline(x + 8, y + 22, W - 16, Theme.C1);
        c.text("ATTEMPTS REMAINING", x + 12, y + 30, Theme.C2);
        for (int i = 0; i < (hard ? 5 : 4); i++) c.fill(x + 150 + i * 12, y + 31, 8, 7, i < attempts ? Theme.HI : Theme.WARN_DIM);
        c.text("BRACKET TOOL: " + (bracketUsed ? "SPENT" : "B READY"), x + 218, y + 30, bracketUsed ? Theme.C1 : Theme.AMBER_CAUTION);
        int rows = count / 2;
        for (int i = 0; i < count; i++) {
            int col = i / rows, row = i % rows;
            int tx = x + 18 + col * 134, ty = y + 50 + row * 22;
            if (i == selected && !solved && !over) c.fill(tx - 4, ty - 2, 120, 17, Theme.C0);
            int color = i == selected ? Theme.HI : Theme.C3;
            c.text((i == selected ? "> " : "  ") + candidates[i], tx, ty, color);
            if (likeness[i] >= 0) c.text("(" + likeness[i] + "/" + password.length() + ")", tx + 64, ty, Theme.C2);
            else if (likeness[i] == -2) c.text("[REMOVED]", tx + 64, ty, Theme.C1);
        }
        c.hline(x + 8, y + H - 37, W - 16, Theme.C1);
        String state = solved ? "ACCESS GRANTED // ENTER TO CONTINUE" : over ? "LOCKOUT // PRESS R TO RESTART" : "UP/DOWN SELECT  ENTER TEST  B BRACKET TOOL";
        c.text(state, x + 12, y + H - 27, solved ? Theme.HI : over ? Theme.WARN : Theme.C2);
        if (daily) c.text("DAILY PUZZLE " + LocalDate.now(), x + 12, y + H - 14, Theme.C1);
        else if (mode == 1) c.text("GAUNTLET " + gauntletWins + "/5", x + 12, y + H - 14, Theme.C1);
        if (over && System.currentTimeMillis() < lockoutUntil) c.outline(x + 2, y + 2, W - 4, H - 4, Theme.WARN);
        c.outline(x, y, W, H, Theme.C1);
    }

    @Override public void preview(Canvas c, int x, int y, int w, int h, long ms) {
        c.fill(x, y, w, h, Theme.BG);
        for (int i = 0; i < 7; i++)
            c.text("0x" + Integer.toHexString((int) (ms / 37 + i * 791) & 0xFFFF).toUpperCase(), x + 5, y + 4 + i * 8, i % 2 == 0 ? Theme.C3 : Theme.C1);
        c.fill(x + (int) (ms / 18 % Math.max(1, w - 10)), y + h - 6, 8, 3, Theme.HI);
    }
}