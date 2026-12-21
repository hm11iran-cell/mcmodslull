package dev.pipboy.pixelated.screen;

/** One-slot navigation request from a page to the device screen (jump to a tab, optionally with an argument). */
public final class Nav {
    public static final class Req { public final String tab, arg; Req(String t, String a) { tab = t; arg = a; } }
    private static volatile Req pending;
    private Nav() {}
    public static void request(String tab, String arg) { pending = new Req(tab, arg == null ? "" : arg); }
    public static Req take() { Req r = pending; pending = null; return r; }
}
