package com.gin.ginboard;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class Shortcuts {
    private Shortcuts() {
    }

    private static String esc(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') b.append("\\\\");
            else if (c == '\n') b.append("\\n");
            else if (c == '=') b.append("\\=");
            else b.append(c);
        }
        return b.toString();
    }

    public static String serialize(Map<String, String> m) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : m.entrySet()) {
            if (e.getKey() == null || e.getKey().trim().isEmpty() || e.getValue() == null) continue;
            if (b.length() > 0) b.append('\n');
            b.append(esc(e.getKey().trim())).append('=').append(esc(e.getValue()));
        }
        return b.toString();
    }

    public static Map<String, String> parse(String s) {
        Map<String, String> m = new LinkedHashMap<>();
        if (s == null) return m;
        for (String line : s.split("\n", -1)) {
            StringBuilder k = new StringBuilder(), v = new StringBuilder();
            StringBuilder cur = k;
            boolean sep = false;
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (c == '\\' && i + 1 < line.length()) {
                    char n = line.charAt(++i);
                    cur.append(n == 'n' ? '\n' : n);
                } else if (c == '=' && !sep) {
                    sep = true;
                    cur = v;
                } else cur.append(c);
            }
            String key = k.toString().trim();
            if (!sep || key.isEmpty()) continue;
            removeIgnoreCase(m, key);
            m.put(key, v.toString());
        }
        return m;
    }

    public static void removeIgnoreCase(Map<String, String> m, String key) {
        m.keySet().removeIf(k -> k.equalsIgnoreCase(key));
    }

    public static String matchCase(String word, String exp) {
        if (word.isEmpty() || exp.isEmpty()) return exp;
        String up = word.toUpperCase(Locale.ROOT);
        if (word.length() >= 2 && word.equals(up) && !word.equals(word.toLowerCase(Locale.ROOT))) return exp.toUpperCase(Locale.ROOT);
        if (Character.isUpperCase(word.charAt(0))) return exp.substring(0, 1).toUpperCase(Locale.ROOT) + exp.substring(1);
        return exp;
    }

    private static String lookup(Map<String, String> m, String w) {
        if (w == null || w.isEmpty()) return null;
        for (Map.Entry<String, String> e : m.entrySet()) if (e.getKey().equalsIgnoreCase(w)) return e.getValue();
        return null;
    }

    public static String find(Map<String, String> m, String composing, String raw) {
        if (composing == null || composing.isEmpty()) return null;
        String v = lookup(m, composing);
        if (v == null) v = lookup(m, raw);
        return v == null ? null : matchCase(composing, v);
    }
}
