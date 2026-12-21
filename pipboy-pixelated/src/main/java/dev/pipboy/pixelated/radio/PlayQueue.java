package dev.pipboy.pixelated.radio;

import java.util.*;

/** Playlist logic with no audio in it: context list, shuffle, repeat modes, "play next" queue and history. */
public final class PlayQueue {
    public enum Repeat { OFF, ALL, ONE }

    private List<Track> context = List.of();
    private int[] order = new int[0];
    private int pos = -1;
    private final Deque<Track> playNext = new ArrayDeque<>();
    private final Deque<Track> history = new ArrayDeque<>();
    private Track current;
    private boolean shuffle;
    public Repeat repeat = Repeat.OFF;
    private final Random rnd;

    public PlayQueue(long seed) { rnd = new Random(seed); }

    public Track current() { return current; }
    public boolean shuffle() { return shuffle; }
    public List<Track> upNext() { return List.copyOf(playNext); }
    public int contextSize() { return context.size(); }

    /** Plays {@code start} (index into list) and makes the list the context. */
    public Track play(List<Track> list, int start) {
        context = new ArrayList<>(list);
        rebuild(start);
        if (current != null) history.push(current);
        current = context.isEmpty() ? null : context.get(Math.max(0, Math.min(start, context.size() - 1)));
        return current;
    }

    private void rebuild(int start) {
        int n = context.size(); order = new int[n];
        for (int i = 0; i < n; i++) order[i] = i;
        if (shuffle && n > 1) {
            for (int i = n - 1; i > 0; i--) { int j = rnd.nextInt(i + 1); int t = order[i]; order[i] = order[j]; order[j] = t; }
            for (int i = 0; i < n; i++) if (order[i] == start) { int t = order[0]; order[0] = order[i]; order[i] = t; break; }   // chosen track first
        }
        pos = 0;
        if (!shuffle) pos = Math.max(0, Math.min(start, n - 1));
    }

    public void setShuffle(boolean on) {
        if (on == shuffle) return;
        int cur = current == null ? -1 : context.indexOf(current);
        shuffle = on; if (!context.isEmpty()) rebuild(Math.max(0, cur));
    }

    public void enqueueNext(Track t) { playNext.addLast(t); }
    public void clearQueue() { playNext.clear(); }

    /** @param auto true when the track ended by itself (repeat-one applies), false for the Next button */
    public Track next(boolean auto) {
        if (auto && repeat == Repeat.ONE && current != null) return current;
        Track n = playNext.pollFirst();
        if (n == null && !context.isEmpty()) {
            if (pos + 1 < order.length) { pos++; n = context.get(order[pos]); }
            else if (repeat == Repeat.ALL || !auto) { rebuild(0); n = context.get(order[0]); }
            else n = null;
        }
        if (n != null) { if (current != null) history.push(current); current = n; }
        return n;
    }

    public Track previous() {
        if (history.isEmpty()) return current;
        Track p = history.pop();
        current = p;
        int i = context.indexOf(p);
        if (i >= 0) for (int k = 0; k < order.length; k++) if (order[k] == i) { pos = k; break; }
        return p;
    }
}
