package dev.pipboy.pixelated.widget;

/** Keyboard modifier state of the key event currently being dispatched (set by the screen, read by widgets). */
public final class Modifiers {
    private Modifiers() {}
    public static boolean ctrl, shift;
}
