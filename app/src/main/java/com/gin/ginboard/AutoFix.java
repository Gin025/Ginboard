package com.gin.ginboard;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class AutoFix {
    private static final String[] ROWS = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};
    private static final double[] OFF = {0, 0.5, 1.5};

    public static final int CANDIDATES = 5000;

    private final Map<Integer, List<String>> byLen = new HashMap<>();
    private final Set<String> known = new HashSet<>();

    public AutoFix(Collection<String> vi, Collection<String> en) {
        int rank = 0;
        for (String w : vi) {
            String l = w.toLowerCase(Locale.ROOT);
            known.add(l);
            if (rank++ < CANDIDATES) byLen.computeIfAbsent(l.length(), k -> new ArrayList<>()).add(l);
        }
        for (String w : en) known.add(w.toLowerCase(Locale.ROOT));
    }

    public void addKnown(String w) {
        known.add(w.toLowerCase(Locale.ROOT));
    }

    private static char base(char c) {
        String f = SearchText.fold(String.valueOf(c));
        return f.isEmpty() ? c : f.charAt(0);
    }

    private static double[] pos(char c) {
        for (int r = 0; r < 3; r++) {
            int i = ROWS[r].indexOf(c);
            if (i >= 0) return new double[]{r, i + OFF[r]};
        }
        return null;
    }

    static boolean neighbors(char a, char b) {
        double[] p = pos(a), q = pos(b);
        if (p == null || q == null || a == b) return false;
        return Math.abs(p[0] - q[0]) <= 1 && Math.abs(p[1] - q[1]) <= 1.0;
    }


    private static String marks(char c) {
        String d = java.text.Normalizer.normalize(String.valueOf(c), java.text.Normalizer.Form.NFD);
        return d.length() > 1 ? d.substring(1) : "";
    }

    private static boolean close(String t, String w) {
        int n = t.length(), m = w.length();
        if (n == m) {
            int i = 0;
            while (i < n && t.charAt(i) == w.charAt(i)) i++;
            if (i == n) return false;
            if (i + 1 < n && t.charAt(i) == w.charAt(i + 1) && t.charAt(i + 1) == w.charAt(i)
                && t.substring(i + 2).equals(w.substring(i + 2))) return true;
            if (!t.substring(i + 1).equals(w.substring(i + 1))) return false;
            char a = t.charAt(i), b = w.charAt(i);
            return base(a) != base(b) && marks(a).equals(marks(b)) && neighbors(base(a), base(b));
        }
        if (n == m + 1) return dropOne(t, w);
        if (m == n + 1) return dropOne(w, t);
        return false;
    }

    private static boolean dropOne(String longer, String shorter) {
        int i = 0;
        while (i < shorter.length() && longer.charAt(i) == shorter.charAt(i)) i++;
        return longer.substring(i + 1).equals(shorter.substring(i));
    }

    public String fix(String word) {
        if (word == null || word.length() < 3 || word.length() > 20) return null;
        for (int i = 0; i < word.length(); i++) if (!Character.isLetter(word.charAt(i))) return null;
        String low = word.toLowerCase(Locale.ROOT);
        boolean cap = Character.isUpperCase(word.charAt(0));
        if (!word.substring(1).equals(low.substring(1))) return null;
        if (known.contains(low)) return null;
        String found = null;
        for (int len = low.length() - 1; len <= low.length() + 1; len++) {
            List<String> l = byLen.get(len);
            if (l == null) continue;
            for (String w : l) {
                if (close(low, w)) {
                    if (found != null && !found.equals(w)) return null;
                    found = w;
                }
            }
        }
        if (found == null) return null;
        return cap ? found.substring(0, 1).toUpperCase(Locale.ROOT) + found.substring(1) : found;
    }
}
