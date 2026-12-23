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

    private static String[] words(String text) {
        return text == null ? new String[0] : text.split("[^\\p{L}\\p{N}]+");
    }

    private static int score(String text, String[] tokens) {
        String[] ws = words(text);
        int total = 0;
        for (String t : tokens) {
            int best = 0;
            for (String w : ws) {
                if (w.equals(t)) {
                    best = 2;
                    break;
                }
                if (best == 0 && w.startsWith(t)) best = 1;
            }
            if (best == 0) return 0;
            total += best;
        }
        return total;
    }

    public static List<String> search(String query, List<String> emojis, int limit) {
        List<String> out = new ArrayList<>();
        String q = SearchText.fold(query == null ? "" : query);
        List<String> tl = new ArrayList<>();
        for (String t : words(q)) if (!t.isEmpty()) tl.add(t);
        if (tl.isEmpty()) return out;
        String[] tokens = tl.toArray(new String[0]);
        final Map<String, Integer> rank = new HashMap<>();
        Map<String, String> v = vi();
        for (String e : emojis) {
            int sv = score(v.get(norm(e)), tokens);
            int r = sv > 0 ? 100 + sv : score(en(e), tokens);
            if (r > 0 && !rank.containsKey(e)) {
                rank.put(e, r);
                out.add(e);
            }
        }
        java.util.Collections.sort(out, (a, b) -> rank.get(b) - rank.get(a));
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    public static String exact(String word, List<String> emojis) {
        String q = SearchText.fold(word == null ? "" : word);
        if (q.isEmpty() || q.contains(" ")) return null;
        Map<String, String> v = vi();
        for (String e : emojis) {
            String t = v.get(norm(e));
            if (t == null) continue;
            for (String w : words(t)) if (w.equals(q)) return e;
        }
        return null;
    }
}
