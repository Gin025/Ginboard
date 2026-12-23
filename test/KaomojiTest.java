import com.gin.ginboard.Kaomoji;
import java.util.HashSet;
import java.util.Set;

public class KaomojiTest {
    static int fail = 0;

    static void ok(boolean c, String m) {
        if (!c) { fail++; System.out.println("FAIL " + m); }
    }

    static void check(String[] a, String name) {
        Set<String> seen = new HashSet<>();
        for (String s : a) {
            ok(s != null && !s.isEmpty(), name + " empty item");
            ok(s.equals(s.trim()), name + " untrimmed: [" + s + "]");
            ok(seen.add(s), name + " duplicate: " + s);
        }
    }

    public static void main(String[] x) {
        ok(Kaomoji.FACES.length >= 60, "faces count " + Kaomoji.FACES.length);
        ok(Kaomoji.SYMBOLS.length >= 150, "symbols count " + Kaomoji.SYMBOLS.length);
        check(Kaomoji.FACES, "faces");
        check(Kaomoji.SYMBOLS, "symbols");
        for (String s : Kaomoji.SYMBOLS) ok(s.codePointCount(0, s.length()) <= 2, "symbol too long: " + s);
        java.util.List<String> sy = java.util.Arrays.asList(Kaomoji.SYMBOLS);
        for (String e : new String[]{"💕", "➕", "➖", "➗", "⛅", "☔", "⚡", "⌚", "⌛", "⏰"}) ok(!sy.contains(e), "color emoji in symbols: " + e);
        java.util.List<String> fa = java.util.Arrays.asList(Kaomoji.FACES);
        ok(!fa.contains("( •_•)>⌐■-■") && !fa.contains("(￢_￢)"), "near-duplicate faces");
        System.out.println(fail == 0 ? "KaomojiTest: ALL OK" : "KaomojiTest: " + fail + " failures");
        System.exit(fail == 0 ? 0 : 1);
    }
}
