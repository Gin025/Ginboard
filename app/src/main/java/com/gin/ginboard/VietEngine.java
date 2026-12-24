package com.gin.ginboard;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class VietEngine {
    public static final int OFF = 0;
    public static final int TELEX = 1;
    public static final int VNI = 2;

    private static final String VOWELS = "aăâeêioôơuưy";
    private static final String[] TONES = {
            "aáàảãạ", "ăắằẳẵặ", "âấầẩẫậ", "eéèẻẽẹ", "êếềểễệ", "iíìỉĩị",
            "oóòỏõọ", "ôốồổỗộ", "ơớờởỡợ", "uúùủũụ", "ưứừửữự", "yýỳỷỹỵ"
    };
    private static final Set<String> INITIALS = new HashSet<>();
    private static final Set<String> FINALS = new HashSet<>();
    private static final Set<String> CLUSTERS = new HashSet<>();

    static {
        for (String s : ("|b|c|ch|d|đ|g|gh|gi|h|k|kh|l|m|n|ng|ngh|nh|p|ph|qu|r|s|t|th|tr|v|x").split("\\|", -1)) INITIALS.add(s);
        for (String s : ("|c|ch|k|m|n|ng|nh|p|t").split("\\|", -1)) FINALS.add(s);
        String[] cl = ("a ă â e ê i o ô ơ u ư y ai ao au ay âu ây eo êu ia iê iu oa oă oe oi ôi ơi oo ua uâ uê ui uô uơ uy ưa ưi ươ ưu yê "
                + "iêu yêu oai oao oay oeo uây uôi uya uyê uyu ươi ươu").split(" ");
        for (String s : cl) {
            CLUSTERS.add(s);
            CLUSTERS.add(strip(s));
        }
        CLUSTERS.add("ưo");
        CLUSTERS.add("uơ");
        CLUSTERS.add("ươu");
        CLUSTERS.add("uou");
        CLUSTERS.add("ưoi");
        CLUSTERS.add("ie");
        CLUSTERS.add("ye");
        CLUSTERS.add("ieu");
        CLUSTERS.add("yeu");
        CLUSTERS.add("uye");
    }

    private VietEngine() {
    }

    static boolean isVowel(char c) {
        return VOWELS.indexOf(c) >= 0;
    }

    static String strip(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) b.append(base(s.charAt(i)));
        return b.toString();
    }

    static char base(char c) {
        switch (c) {
            case 'ă':
            case 'â':
                return 'a';
            case 'ê':
                return 'e';
            case 'ô':
            case 'ơ':
                return 'o';
            case 'ư':
                return 'u';
            case 'đ':
                return 'd';
            default:
                return c;
        }
    }

    private static char circ(char c) {
        if (c == 'a') return 'â';
        if (c == 'e') return 'ê';
        if (c == 'o') return 'ô';
        return c;
    }

    private static final class St {
        final List<Character> l = new ArrayList<>();
        final List<Boolean> u = new ArrayList<>();
        int tone = 0;
        int standaloneW = -1;
        boolean literal = false;

        void add(char c, boolean up) {
            l.add(c);
            u.add(up);
        }

        char get(int i) {
            return l.get(i);
        }

        void set(int i, char c) {
            l.set(i, c);
        }

        int size() {
            return l.size();
        }

        String str() {
            StringBuilder b = new StringBuilder();
            for (char c : l) b.append(c);
            return b.toString();
        }
    }

    /** Returns {start, end} of the vowel cluster, or null when the word has no vowel. */
    private static int[] cluster(String s) {
        int n = s.length();
        int i = 0;
        while (i < n && !isVowel(s.charAt(i))) i++;
        if (i >= n) return null;
        if (i == 1 && s.charAt(0) == 'q' && s.charAt(1) == 'u' && n > 2 && isVowel(s.charAt(2))) i = 2;
        if (i == 1 && s.charAt(0) == 'g' && s.charAt(1) == 'i' && n > 2 && isVowel(s.charAt(2))) i = 2;
        int j = i;
        while (j < n && isVowel(s.charAt(j))) j++;
        return new int[]{i, j};
    }

    private static boolean hasVowel(St st) {
        for (char c : st.l) if (isVowel(c)) return true;
        return false;
    }

    private static int findFamily(St st, char fam) {
        int[] cl = cluster(st.str());
        if (cl == null) return -1;
        for (int i = cl[1] - 1; i >= cl[0]; i--) {
            if (base(st.get(i)) == fam) return i;
        }
        return -1;
    }

    private static boolean toneKey(St st, int t, char lit, boolean up) {
        if (!hasVowel(st)) return false;
        if (st.tone == t) {
            st.tone = 0;
            st.add(lit, up);
            st.literal = true;
        } else {
            st.tone = t;
        }
        return true;
    }

    private static boolean circKey(St st, char fam, char lit, boolean up) {
        int idx = findFamily(st, fam);
        if (idx < 0) return false;
        char v = st.get(idx);
        if (v == fam) {
            st.set(idx, circ(fam));
        } else if (v == circ(fam)) {
            st.set(idx, fam);
            st.add(lit, up);
            st.literal = true;
        } else {
            st.set(idx, circ(fam));
        }
        return true;
    }

    /** Horn / breve key (Telex w, VNI 7). */
    private static boolean hornKey(St st, char lit, boolean up, boolean allowStandalone, boolean breveOnlyA) {
        String s = st.str();
        if (st.standaloneW >= 0 && st.standaloneW == st.size() - 1 && st.get(st.standaloneW) == 'ư') {
            st.set(st.standaloneW, lit);
            st.standaloneW = -1;
            st.literal = true;
            return true;
        }
        int[] cl = cluster(s);
        if (cl != null) {
            for (int i = cl[0]; i < cl[1] - 1; i++) {
                char a = st.get(i);
                char b = st.get(i + 1);
                if ((a == 'u' || a == 'ư') && (b == 'o' || b == 'ơ' || b == 'ô')) {
                    if (a == 'ư' && b == 'ơ') {
                        st.set(i, 'u');
                        st.set(i + 1, 'o');
                        st.add(lit, up);
            st.literal = true;
                    } else {
                        st.set(i, 'ư');
                        st.set(i + 1, 'ơ');
                    }
                    return true;
                }
            }
            int idx = -1;
            String c = s.substring(cl[0], cl[1]);
            String sc = strip(c);
            int oa = sc.indexOf("oa");
            if (oa >= 0) {
                idx = cl[0] + oa + 1;
            } else {
                for (int i = cl[0]; i < cl[1]; i++) {
                    char b = base(st.get(i));
                    if (b == 'u' || b == 'o') {
                        idx = i;
                        break;
                    }
                }
                if (idx < 0) {
                    for (int i = cl[0]; i < cl[1]; i++) {
                        if (base(st.get(i)) == 'a') {
                            idx = i;
                            break;
                        }
                    }
                }
            }
            if (idx >= 0) {
                char v = st.get(idx);
                switch (v) {
                    case 'a':
                    case 'â':
                        st.set(idx, 'ă');
                        return true;
                    case 'o':
                    case 'ô':
                        st.set(idx, 'ơ');
                        return true;
                    case 'u':
                        st.set(idx, 'ư');
                        return true;
                    case 'ă':
                        st.set(idx, 'a');
                        st.add(lit, up);
            st.literal = true;
                        return true;
                    case 'ơ':
                        st.set(idx, 'o');
                        st.add(lit, up);
            st.literal = true;
                        return true;
                    case 'ư':
                        st.set(idx, 'u');
                        st.add(lit, up);
            st.literal = true;
                        return true;
                    default:
                        break;
                }
            }
            return false;
        }
        if (allowStandalone) {
            st.add('ư', up);
            st.standaloneW = st.size() - 1;
            return true;
        }
        return false;
    }

    private static boolean breveKey(St st, char lit, boolean up) {
        int idx = findFamily(st, 'a');
        if (idx < 0) return false;
        char v = st.get(idx);
        if (v == 'ă') {
            st.set(idx, 'a');
            st.add(lit, up);
            st.literal = true;
        } else {
            st.set(idx, 'ă');
        }
        return true;
    }

    private static boolean dKey(St st, char lit, boolean up) {
        if (st.size() == 0) return false;
        char f = st.get(0);
        if (f == 'd') {
            st.set(0, 'đ');
            return true;
        }
        if (f == 'đ') {
            st.set(0, 'd');
            st.add(lit, up);
            st.literal = true;
            return true;
        }
        int n = st.size() - 1;
        boolean vowel = false;
        for (int i = 0; i < st.size(); i++) if ("aăâeêioôơuưy".indexOf(base(st.get(i))) >= 0) vowel = true;
        if (!vowel && n > 0) {
            if (st.get(n) == 'd') {
                st.set(n, 'đ');
                return true;
            }
            if (st.get(n) == 'đ') {
                st.set(n, 'd');
                st.add(lit, up);
                st.literal = true;
                return true;
            }
        }
        return false;
    }

    public static final int DEL_CLEAR = 0, DEL_REPROCESS = 1, DEL_LITERAL = 2;

    public static final class Del {
        public final int kind;
        public final String raw;
        public final String text;

        Del(int kind, String raw, String text) {
            this.kind = kind;
            this.raw = raw;
            this.text = text;
        }
    }

    public static Del deleteStep(String raw, String composing, int mode, boolean modern, boolean strict) {
        return deleteStep(raw, composing, mode, modern, strict, false);
    }

    public static String processPlus(String raw, int mode, boolean modern, boolean strict, boolean plus) {
        if (!plus || mode != TELEX) return process(raw, mode, modern, strict);
        String ex = TelexPlus.expand(raw);
        String r = process(ex, mode, modern, strict);
        if (strict && r.equals(ex) && !ex.equals(raw)) return process(raw, mode, modern, strict);
        return r;
    }

    public static Del deleteStep(String raw, String composing, int mode, boolean modern, boolean strict, boolean plus) {
        if (composing.length() <= 1) return new Del(DEL_CLEAR, "", "");
        String target = composing.substring(0, composing.length() - 1);
        String pop = raw.substring(0, raw.length() - 1);
        if (processPlus(target, mode, modern, strict, plus).equals(target)) return new Del(DEL_REPROCESS, target, target);
        if (processPlus(pop, mode, modern, strict, plus).equals(target)) return new Del(DEL_REPROCESS, pop, target);
        return new Del(DEL_LITERAL, "", target);
    }

    public static String process(String raw, int mode, boolean modernTone) {
        return process(raw, mode, modernTone, false);
    }

    public static String process(String raw, int mode, boolean modernTone, boolean strict) {
        if (mode == OFF || raw.isEmpty()) return raw;
        St st = new St();
        for (int k = 0; k < raw.length(); k++) {
            char ch = raw.charAt(k);
            char c = Character.toLowerCase(ch);
            boolean up = Character.isUpperCase(ch);
            if (!Character.isLetterOrDigit(c)) return raw;
            if (st.literal) {
                st.add(c, up);
                continue;
            }
            int[] dt = decompose(c);
            if (dt != null) {
                st.add((char) dt[0], up);
                st.tone = dt[1];
                continue;
            }
            if (mode == TELEX) {
                int t = "sfrxj".indexOf(c) + 1;
                if (t > 0 && toneKey(st, t, c, up)) continue;
                if (c == 'z' && st.tone != 0) {
                    st.tone = 0;
                    continue;
                }
                if (c == 'd' && dKey(st, c, up)) continue;
                if ((c == 'a' || c == 'e' || c == 'o') && circKey(st, c, c, up)) continue;
                if (c == 'w' && hornKey(st, c, up, true, false)) continue;
                st.add(c, up);
            } else {
                if (c >= '1' && c <= '5' && toneKey(st, c - '0', c, up)) continue;
                if (c == '0' && st.tone != 0) {
                    st.tone = 0;
                    continue;
                }
                if (c == '6') {
                    int ia = findFamily(st, 'a');
                    int ie = findFamily(st, 'e');
                    int io = findFamily(st, 'o');
                    int best = Math.max(ia, Math.max(ie, io));
                    if (best >= 0) {
                        char fam = base(st.get(best));
                        if (circKey(st, fam, c, up)) continue;
                    }
                }
                if (c == '7' && hornKey(st, c, up, false, false)) continue;
                if (c == '8' && breveKey(st, c, up)) continue;
                if (c == '9' && dKey(st, c, up)) continue;
                st.add(c, up);
            }
        }
        int z = st.size();
        if (!st.literal && z >= 2 && st.get(z - 1) == 'ơ' && st.get(z - 2) == 'ư') {
            String ini = st.str().substring(0, z - 2);
            if (ini.equals("h") || ini.equals("th") || ini.equals("kh")) st.set(z - 2, 'u');
        }
        String s = st.str();
        if (st.literal) return render(st, -1);
        int[] cl = cluster(s);
        if (cl == null) {
            if (st.tone != 0) return strict ? raw : keepPrev(raw, mode, modernTone);
            return render(st, -1);
        }
        String init = s.substring(0, cl[0]);
        String vow = s.substring(cl[0], cl[1]);
        String fin = s.substring(cl[1]);
        if (!INITIALS.contains(init) || !FINALS.contains(fin) || !CLUSTERS.contains(vow)) return strict ? raw : keepPrev(raw, mode, modernTone);
        if (st.tone == 0) return render(st, -1);
        return render(st, cl[0] + tonePos(vow, !fin.isEmpty(), modernTone));
    }

    private static String keepPrev(String raw, int mode, boolean modernTone) {
        if (raw.length() <= 1) return raw;
        return process(raw.substring(0, raw.length() - 1), mode, modernTone) + raw.charAt(raw.length() - 1);
    }

    static int tonePos(String v, boolean hasFinal, boolean modern) {
        int last = -1;
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            if (c == 'ă' || c == 'â' || c == 'ê' || c == 'ô' || c == 'ơ' || c == 'ư') last = i;
        }
        if (last >= 0) return last;
        int n = v.length();
        if (n == 1) return 0;
        if (n == 3) return 1;
        if (hasFinal) return 1;
        if (modern && (v.equals("oa") || v.equals("oe") || v.equals("uy"))) return 1;
        return 0;
    }

    private static String render(St st, int tonePos) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < st.size(); i++) {
            char c = st.get(i);
            if (i == tonePos) c = withTone(c, st.tone);
            if (st.u.get(i)) c = Character.toUpperCase(c);
            b.append(c);
        }
        return b.toString();
    }

    static int[] decompose(char c) {
        for (String row : TONES) {
            int i = row.indexOf(c);
            if (i > 0) return new int[]{row.charAt(0), i};
        }
        return null;
    }

    static char withTone(char v, int tone) {
        for (String row : TONES) {
            if (row.charAt(0) == v) return row.charAt(tone);
        }
        return v;
    }
}
