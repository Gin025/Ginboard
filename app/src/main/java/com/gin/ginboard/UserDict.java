package com.gin.ginboard;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class UserDict {
    public static final int MAX = 3000;

    private final Map<String, Integer> count = new HashMap<>();
    private final Map<String, String> spell = new HashMap<>();
    private final Map<String, Integer> pair = new HashMap<>();
    private final Map<String, String> pairSpell = new HashMap<>();

    private static String key(String w) {
        return w.toLowerCase(Locale.ROOT);
    }

    static boolean wordOk(String w) {
        if (w == null || w.length() < 2 || w.length() > 30) return false;
        for (int i = 0; i < w.length(); i++) if (!Character.isLetter(w.charAt(i))) return false;
        return true;
    }

    public void learn(String prev, String word) {
        if (!wordOk(word)) return;
        String k = key(word);
        count.merge(k, 1, Integer::sum);
        spell.putIfAbsent(k, word);
        if (wordOk(prev)) {
            String pk = key(prev) + " " + k;
            pair.merge(pk, 1, Integer::sum);
            pairSpell.putIfAbsent(pk, word);
        }
        trim(count, spell);
        trim(pair, pairSpell);
    }

    private static void trim(Map<String, Integer> m, Map<String, String> sp) {
        if (m.size() <= MAX) return;
        List<Map.Entry<String, Integer>> l = new ArrayList<>(m.entrySet());
        l.sort((x, y) -> y.getValue() - x.getValue());
        for (int i = MAX * 3 / 4; i < l.size(); i++) {
            m.remove(l.get(i).getKey());
            sp.remove(l.get(i).getKey());
        }
    }

    public int size() {
        return count.size() + pair.size();
    }

    public List<String> prefix(String p, int n) {
        List<String> out = new ArrayList<>();
        if (p == null || p.isEmpty()) return out;
        String lp = key(p), fp = SearchText.fold(p);
        List<Map.Entry<String, Integer>> l = new ArrayList<>();
        for (Map.Entry<String, Integer> e : count.entrySet()) {
            String k = e.getKey();
            if (k.equals(lp)) continue;
            if (k.startsWith(lp) || SearchText.fold(k).startsWith(fp)) l.add(e);
        }
        l.sort((x, y) -> y.getValue() != x.getValue().intValue() ? y.getValue() - x.getValue() : x.getKey().compareTo(y.getKey()));
        for (int i = 0; i < l.size() && out.size() < n; i++) out.add(spell.get(l.get(i).getKey()));
        return out;
    }

    public List<String> next(String prev, int n) {
        List<String> out = new ArrayList<>();
        if (!wordOk(prev)) return out;
        String pre = key(prev) + " ";
        List<Map.Entry<String, Integer>> l = new ArrayList<>();
        for (Map.Entry<String, Integer> e : pair.entrySet()) if (e.getKey().startsWith(pre)) l.add(e);
        l.sort((x, y) -> y.getValue() != x.getValue().intValue() ? y.getValue() - x.getValue() : x.getKey().compareTo(y.getKey()));
        for (int i = 0; i < l.size() && out.size() < n; i++) out.add(pairSpell.get(l.get(i).getKey()));
        return out;
    }

    public String serialize() {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Integer> e : count.entrySet())
            b.append('w').append('\t').append(spell.get(e.getKey())).append('\t').append(e.getValue()).append('\n');
        for (Map.Entry<String, Integer> e : pair.entrySet()) {
            String[] ab = e.getKey().split(" ", 2);
            b.append('p').append('\t').append(ab[0]).append('\t').append(pairSpell.get(e.getKey())).append('\t').append(e.getValue()).append('\n');
        }
        return b.toString();
    }

    public static UserDict parse(String s) {
        UserDict d = new UserDict();
        if (s == null) return d;
        for (String line : s.split("\n")) {
            String[] f = line.split("\t");
            try {
                if (f.length == 3 && f[0].equals("w") && wordOk(f[1])) {
                    String k = key(f[1]);
                    d.count.put(k, Integer.parseInt(f[2]));
                    d.spell.put(k, f[1]);
                } else if (f.length == 4 && f[0].equals("p") && wordOk(f[1]) && wordOk(f[2])) {
                    String pk = key(f[1]) + " " + key(f[2]);
                    d.pair.put(pk, Integer.parseInt(f[3]));
                    d.pairSpell.put(pk, f[2]);
                }
            } catch (NumberFormatException e) {
            }
        }
        return d;
    }
}
