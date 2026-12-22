import com.gin.ginboard.VietEngine;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.Normalizer;
import java.util.*;

public class Sim {
    static int MODE;
    static boolean MOD, STRICT;
    static StringBuilder raw = new StringBuilder(), out = new StringBuilder();
    static String comp = "";

    static void reset() { raw.setLength(0); comp = ""; out.setLength(0); }
    static String screen() { return out + comp; }

    static void key(char c) {
        boolean letter = Character.isLetter(c) || (MODE == VietEngine.VNI && Character.isDigit(c) && raw.length() > 0);
        if (letter) {
            raw.append(c);
            comp = VietEngine.process(raw.toString(), MODE, MOD, STRICT);
        } else {
            out.append(comp).append(c);
            raw.setLength(0);
            comp = "";
        }
    }

    static void del() {
        if (raw.length() > 0) {
            VietEngine.Del d = VietEngine.deleteStep(raw.toString(), comp, MODE, MOD, STRICT);
            if (d.kind == VietEngine.DEL_REPROCESS) {
                raw.setLength(0);
                raw.append(d.raw);
                comp = VietEngine.process(raw.toString(), MODE, MOD, STRICT);
            } else {
                if (d.kind == VietEngine.DEL_LITERAL) out.append(d.text);
                raw.setLength(0);
                comp = "";
            }
        } else if (out.length() > 0) out.setLength(out.length() - 1);
    }

    static String deleteProblem(String w, String keys) {
        reset();
        for (char c : keys.toCharArray()) key(c);
        if (!screen().equals(w)) return null;
        String want = w;
        while (!want.isEmpty()) {
            del();
            want = want.substring(0, want.length() - 1);
            if (!screen().equals(want)) return "DEL " + w + " -> " + screen() + " (want " + want + ")";
        }
        reset();
        for (char c : keys.toCharArray()) key(c);
        del();
        char last = w.charAt(w.length() - 1);
        if ("bcdghklmnpqtvy".indexOf(last) >= 0) {
            key(last);
            if (!screen().equals(w)) return "RETYPE " + w + " -> " + screen();
        }
        return null;
    }

    static String typeWord(String keys) {
        reset();
        for (char c : keys.toCharArray()) key(c);
        key(' ');
        return screen().trim();
    }

    static String telex(String w, boolean toneEnd) {
        StringBuilder r = new StringBuilder();
        String tone = "";
        for (char ch : w.toCharArray()) {
            boolean up = Character.isUpperCase(ch);
            char c = Character.toLowerCase(ch);
            String d = Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD);
            char b = d.charAt(0);
            String k = String.valueOf(b), t = "";
            for (char m : d.substring(1).toCharArray()) {
                if (m == '\u0302') k = "" + b + b;
                else if (m == '\u0306' || m == '\u031B') k = b + "w";
                else if (m == '\u0301') t = "s";
                else if (m == '\u0300') t = "f";
                else if (m == '\u0309') t = "r";
                else if (m == '\u0303') t = "x";
                else if (m == '\u0323') t = "j";
            }
            if (c == 'đ') k = "dd";
            if (up) k = Character.toUpperCase(k.charAt(0)) + k.substring(1);
            r.append(k);
            if (!t.isEmpty()) { if (toneEnd) tone = t; else r.append(t); }
        }
        return r + tone;
    }

    static String vni(String w) {
        StringBuilder r = new StringBuilder();
        String tone = "";
        for (char ch : w.toCharArray()) {
            char c = Character.toLowerCase(ch);
            String d = Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD);
            char b = d.charAt(0);
            String k = String.valueOf(b);
            for (char m : d.substring(1).toCharArray()) {
                if (m == '\u0302') k = b + "6";
                else if (m == '\u0306') k = b + "8";
                else if (m == '\u031B') k = b + "7";
                else if (m == '\u0301') tone = "1";
                else if (m == '\u0300') tone = "2";
                else if (m == '\u0309') tone = "3";
                else if (m == '\u0303') tone = "4";
                else if (m == '\u0323') tone = "5";
            }
            if (c == 'đ') k = "d9";
            if (Character.isUpperCase(ch)) k = Character.toUpperCase(k.charAt(0)) + k.substring(1);
            r.append(k);
        }
        return r + tone;
    }

    static boolean ok(String keys, String want) {
        MOD = false;
        if (typeWord(keys).equals(want)) return true;
        MOD = true;
        boolean r = typeWord(keys).equals(want);
        MOD = false;
        return r;
    }

    static List<String> words(String path) throws Exception {
        List<String> ws = new ArrayList<>();
        for (String w : Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8)) {
            w = Normalizer.normalize(w.trim(), Normalizer.Form.NFC);
            if (w.isEmpty() || w.contains(" ")) continue;
            boolean na = false;
            for (char c : w.toCharArray()) if (c > 127) na = true;
            if (na) ws.add(w);
        }
        return ws;
    }

    public static void main(String[] a) throws Exception {
        STRICT = Arrays.asList(a).contains("strict");
        boolean write = Arrays.asList(a).contains("--write");
        String tag = STRICT ? "strict" : "normal";
        Path known = Paths.get(a[1]);
        Set<String> knownLines = new TreeSet<>();
        if (Files.exists(known)) for (String l : Files.readAllLines(known, StandardCharsets.UTF_8)) if (!l.isBlank()) knownLines.add(l);
        Set<String> fails = new TreeSet<>();
        List<String> delProblems = new ArrayList<>();
        for (String w : words(a[0])) {
            String[][] cases = {
                {"telex-end", w, telex(w, true)},
                {"telex-mid", w, telex(w, false)},
                {"telex-cap", Character.toUpperCase(w.charAt(0)) + w.substring(1), null},
                {"telex-upper", w.toUpperCase(), null},
                {"vni", w, vni(w)},
            };
            cases[2][2] = telex(cases[2][1], true);
            cases[3][2] = telex(cases[3][1], true);
            for (String[] cs : cases) {
                MODE = cs[0].equals("vni") ? VietEngine.VNI : VietEngine.TELEX;
                if (!ok(cs[2], cs[1])) fails.add(cs[0] + "\t" + tag + "\t" + cs[1] + "\t" + cs[2] + "\t" + typeWord(cs[2]));
                else {
                    MOD = false;
                    String p = deleteProblem(cs[1], cs[2]);
                    if (p != null) { MOD = true; p = deleteProblem(cs[1], cs[2]) == null ? null : p; MOD = false; }
                    if (p != null) delProblems.add(cs[0] + " " + p);
                }
            }
        }
        if (write) {
            Set<String> keep = new TreeSet<>();
            for (String l : knownLines) if (!l.split("\t")[1].equals(tag)) keep.add(l);
            keep.addAll(fails);
            Files.write(known, keep, StandardCharsets.UTF_8);
            System.out.println("wrote " + fails.size() + " " + tag + " known failures");
            return;
        }
        int bad = 0;
        for (String p : delProblems) { System.out.println(p); bad++; }
        Set<String> knownTagged = new TreeSet<>();
        for (String l : knownLines) if (l.split("\t")[1].equals(tag)) knownTagged.add(l);
        for (String f : fails) if (!knownTagged.contains(f)) {
            String key = f.substring(0, f.lastIndexOf('\t'));
            boolean changed = false;
            for (String k : knownTagged) if (k.substring(0, k.lastIndexOf('\t')).equals(key)) changed = true;
            System.out.println((changed ? "CHANGED " : "NEW ") + f);
            bad++;
        }
        for (String k : knownTagged) if (!fails.contains(k)) {
            String key = k.substring(0, k.lastIndexOf('\t'));
            boolean stillFails = false;
            for (String f : fails) if (f.substring(0, f.lastIndexOf('\t')).equals(key)) stillFails = true;
            if (!stillFails) { System.out.println("FIXED (remove from known list) " + k); bad++; }
        }
        System.out.println(bad == 0 ? "Sim " + tag + ": ALL OK (" + fails.size() + " known)" : "Sim " + tag + ": " + bad + " problems");
        System.exit(bad == 0 ? 0 : 1);
    }
}
