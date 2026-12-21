package dev.pipboy.pixelated.onboard;

/** Pure state machine of the first-run guide: steps, the chosen model and theme, hover previews. No Minecraft types. */
public final class OnboardFlow {
    public enum Step { WELCOME, MODEL, THEME, TOUR_TABS, TOUR_SHORTCUTS, TOUR_PAGE, TOUR_BOTTOM, DONE }

    public static final int MODELS = 3;
    private final int themes;
    private Step step = Step.WELCOME;
    private int model, theme;
    private int hoverModel = -1, hoverTheme = -1;
    private boolean skipped;

    public OnboardFlow(int themeCount, int startModel, int startTheme) {
        this.themes = themeCount; this.model = clampM(startModel); this.theme = Math.max(0, Math.min(themeCount - 1, startTheme));
    }

    private static int clampM(int m) { return Math.max(0, Math.min(MODELS - 1, m)); }

    public Step step() { return step; }
    public boolean done() { return step == Step.DONE; }
    public boolean skipped() { return skipped; }
    public int model() { return model; }
    public int theme() { return theme; }
    /** Model to show now: the hovered one, else the chosen one. */
    public int shownModel() { return hoverModel >= 0 ? hoverModel : model; }
    public int shownTheme() { return hoverTheme >= 0 ? hoverTheme : theme; }
    public int number() { return step.ordinal() + 1; }
    public int total() { return Step.values().length - 1; }

    public void hoverModel(int i) { hoverModel = i >= 0 && i < MODELS ? i : -1; }
    public void hoverTheme(int i) { hoverTheme = i >= 0 && i < themes ? i : -1; }
    public void chooseModel(int i) { if (i >= 0 && i < MODELS) model = i; }
    public void chooseTheme(int i) { if (i >= 0 && i < themes) theme = i; }

    public void next() {
        hoverModel = -1; hoverTheme = -1;
        if (step != Step.DONE) step = Step.values()[step.ordinal() + 1];
    }
    public void back() {
        hoverModel = -1; hoverTheme = -1;
        if (step.ordinal() > 0 && step != Step.DONE) step = Step.values()[step.ordinal() - 1];
    }
    /** Leave now, keeping whatever is chosen so far. */
    public void skip() { skipped = true; step = Step.DONE; hoverModel = -1; hoverTheme = -1; }
    public boolean isTour() { return step.ordinal() >= Step.TOUR_TABS.ordinal() && step != Step.DONE; }
}
