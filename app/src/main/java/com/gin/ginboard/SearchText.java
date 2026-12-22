package com.gin.ginboard;

import java.text.Normalizer;
import java.util.Locale;

public final class SearchText {
    private SearchText() {
    }

    static String fold(String s) {
        String d = Normalizer.normalize(s.replace('đ', 'd').replace('Đ', 'D'), Normalizer.Form.NFD);
        StringBuilder b = new StringBuilder(d.length());
        for (int i = 0; i < d.length(); i++) {
            char c = d.charAt(i);
            if (Character.getType(c) != Character.NON_SPACING_MARK) b.append(c);
        }
        return b.toString().toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }

    public static boolean matches(String title, String query) {
        String q = fold(query);
        if (q.isEmpty()) return false;
        return fold(title).contains(q);
    }

    public static boolean hit(String group, String title, String query) {
        return matches(title, query) || matches(group, query);
    }
}
