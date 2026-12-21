package dev.pipboy.pixelated.guide;

import com.google.gson.Gson;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Guide articles loaded from the language JSON (translatable); pure Java, no Minecraft classes. */
public final class GuideData {
    public static final class Link { public String tab = "", id = "", label = ""; }
    public static final class Page {
        public String h = "", art, live;
        public List<String> p = new ArrayList<>(), b = new ArrayList<>();
        public List<Link> links = new ArrayList<>();
    }
    public static final class Chapter {
        public String id = "", title = "", since;
        public List<Page> pages = new ArrayList<>();
    }

    public int version;
    public String lang = "en_us";
    public List<Chapter> chapters = new ArrayList<>();

    private static final Gson GSON = new Gson();

    public static GuideData parse(InputStream in) {
        GuideData d = GSON.fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), GuideData.class);
        return d == null ? new GuideData() : d;
    }

    /** Tries the given language, then en_us, then an empty guide. */
    public static GuideData load(String lang) {
        for (String l : new String[]{lang == null ? "en_us" : lang.toLowerCase(Locale.ROOT), "en_us"}) {
            try (InputStream in = GuideData.class.getResourceAsStream("/assets/pipboy_pixelated/guide/" + l + ".json")) {
                if (in != null) return parse(in);
            } catch (Exception ignored) { /* try next */ }
        }
        return new GuideData();
    }

    public int indexOf(String id) {
        for (int i = 0; i < chapters.size(); i++) if (chapters.get(i).id.equals(id)) return i;
        return -1;
    }

    /** Indices of chapters whose title or text contains every word of the query (case-insensitive). */
    public List<Integer> search(String query) {
        List<Integer> out = new ArrayList<>();
        String[] words = query == null ? new String[0] : query.toLowerCase(Locale.ROOT).trim().split("\\s+");
        for (int i = 0; i < chapters.size(); i++) {
            if (words.length == 0 || words[0].isEmpty()) { out.add(i); continue; }
            String hay = text(chapters.get(i)).toLowerCase(Locale.ROOT);
            boolean all = true;
            for (String w : words) if (!hay.contains(w)) { all = false; break; }
            if (all) out.add(i);
        }
        return out;
    }

    public static String text(Chapter c) {
        StringBuilder sb = new StringBuilder(c.title);
        for (Page p : c.pages) {
            sb.append(' ').append(p.h);
            for (String s : p.p) sb.append(' ').append(s);
            for (String s : p.b) sb.append(' ').append(s);
        }
        return sb.toString();
    }
}
