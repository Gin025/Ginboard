package com.gin.ginboard;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class EmojiSearch {
    private EmojiSearch() {
    }

    private static Map<String, String> vi;
    private static final Map<String, String> en = new HashMap<>();

    static String norm(String e) {
        return e.replace("\uFE0F", "");
    }

    private static synchronized Map<String, String> vi() {
        if (vi == null) {
            Map<String, String> m = new HashMap<>();
            for (String line : EmojiWords.VI) {
                int t = line.indexOf('\t');
                if (t > 0) m.put(norm(line.substring(0, t)), SearchText.fold(line.substring(t + 1)));
            }
            vi = m;
        }
        return vi;
    }

    private static synchronized String en(String e) {
        String n = en.get(e);
        if (n != null) return n;
        StringBuilder b = new StringBuilder();
        try {
            for (int i = 0; i < e.length(); ) {
                int cp = e.codePointAt(i);
                i += Character.charCount(cp);
                if (cp == 0xFE0F || cp == 0x200D || (cp >= 0x1F3FB && cp <= 0x1F3FF)) continue;
                String name = Character.getName(cp);
                if (name != null) b.append(name).append(' ');
            }
        } catch (Exception ex) {
        }
        n = SearchText.fold(b.toString());
        en.put(e, n);
        return n;
    }

    private static boolean all(String text, String[] tokens) {
        if (text == null || text.isEmpty()) return false;
        for (String t : tokens) if (!text.contains(t)) return false;
        return true;
    }

    public static List<String> search(String query, List<String> emojis, int limit) {
        List<String> out = new ArrayList<>();
        String q = SearchText.fold(query == null ? "" : query);
        if (q.isEmpty()) return out;
        String[] tokens = q.split(" ");
        List<String> second = new ArrayList<>();
        Map<String, String> v = vi();
        for (String e : emojis) {
            if (all(v.get(norm(e)), tokens)) out.add(e);
            else if (all(en(e), tokens)) second.add(e);
        }
        out.addAll(second);
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }
}
