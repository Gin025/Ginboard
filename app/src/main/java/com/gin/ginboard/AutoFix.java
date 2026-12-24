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

    private static final Set<String> INI = new HashSet<>(java.util.Arrays.asList(
            "", "b", "c", "ch", "d", "g", "gh", "gi", "h", "k", "kh", "l", "m", "n", "ng", "ngh", "nh", "p", "ph", "qu", "r", "s", "t", "th", "tr", "v", "x"));
    private static final Set<String> FIN = new HashSet<>(java.util.Arrays.asList("", "c", "ch", "m", "n", "ng", "nh", "p", "t"));
    private static final Set<String> VOW = new HashSet<>(java.util.Arrays.asList((
            "a e i o u y ai ao au ay eo eu ia ie iu oa oe oi oo ua ue ui uo uu uy ye "
            + "ieu yeu oai oao oay oeo uay uoi uya uye uyu uou").split(" ")));

    public static boolean validShape(String w) {
        String f = SearchText.fold(w);
        if (f.isEmpty()) return false;
        int v = 0;
        while (v < f.length() && "aeiouy".indexOf(f.charAt(v)) < 0) v++;
        int e = v;
        while (e < f.length() && "aeiouy".indexOf(f.charAt(e)) >= 0) e++;
        if (v == e) return false;
        String ini = f.substring(0, v), vow = f.substring(v, e), fin = f.substring(e);
        if (!INI.contains(ini) || !FIN.contains(fin)) {
            if (!(ini.equals("g") || ini.equals("q")) || !FIN.contains(fin)) return false;
        }
        if (VOW.contains(vow)) return true;
        return (ini.equals("g") && vow.startsWith("i") && VOW.contains(vow.substring(1)))
                || (ini.equals("q") && vow.startsWith("u") && VOW.contains(vow.substring(1)));
    }

    private static boolean hasMark(String w) {
        return !SearchText.fold(w).equals(w.toLowerCase(Locale.ROOT));
    }

    public AutoFix(Collection<String> vi, Collection<String> en) {
        int rank = 0;
        for (String w : vi) {
            String l = w.toLowerCase(Locale.ROOT);
            known.add(l);
            if (rank++ < CANDIDATES && l.length() >= 3 && validShape(l)) byLen.computeIfAbsent(l.length(), k -> new ArrayList<>()).add(l);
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
            if (i == n - 1) return false;
            char a = t.charAt(i), b = w.charAt(i);
            return base(a) != base(b) && marks(a).equals(marks(b)) && neighbors(base(a), base(b));
        }
        if (n == m + 1) return dropOne(t, w) && !extraAtEnd(t, w);
        if (m == n + 1) return dropOne(w, t);
        return false;
    }

    private static boolean dropOne(String longer, String shorter) {
        int i = 0;
        while (i < shorter.length() && longer.charAt(i) == shorter.charAt(i)) i++;
        if (!marks(longer.charAt(i)).isEmpty() || longer.charAt(i) == 'đ') return false;
        return longer.substring(i + 1).equals(shorter.substring(i));
    }

    private static boolean extraAtEnd(String typo, String w) {
        int n = typo.length();
        if (n != w.length() + 1 || !typo.startsWith(w)) return false;
        return true;
    }

    public String fix(String word) {
        if (word == null || word.length() < 3 || word.length() > 20) return null;
        for (int i = 0; i < word.length(); i++) if (!Character.isLetter(word.charAt(i))) return null;
        String low = word.toLowerCase(Locale.ROOT);
        boolean cap = Character.isUpperCase(word.charAt(0));
        if (!word.substring(1).equals(low.substring(1))) return null;
        if (known.contains(low)) return null;
        if (!hasMark(low) || validShape(low)) return null;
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
