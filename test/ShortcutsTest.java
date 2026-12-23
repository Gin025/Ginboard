import com.gin.ginboard.Shortcuts;
import java.util.LinkedHashMap;
import java.util.Map;

public class ShortcutsTest {
    static int fail = 0;

    static void eq(Object got, Object want, String m) {
        if (want == null ? got != null : !want.equals(got)) { fail++; System.out.println("FAIL " + m + ": got " + got + " want " + want); }
    }

    public static void main(String[] a) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("ko", "không");
        m.put("ddc", "được");
        m.put("x=y", "a\\b\nc=d");
        m.put("", "rỗng");
        String s = Shortcuts.serialize(m);
        Map<String, String> back = Shortcuts.parse(s);
        eq(back.get("x=y"), "a\\b\nc=d", "roundtrip special chars");
        eq(back.get("ko"), "không", "roundtrip simple");
        eq(back.containsKey(""), false, "empty key dropped");
        eq(Shortcuts.parse("").size(), 0, "parse empty");
        eq(Shortcuts.parse(null).size(), 0, "parse null");
        Map<String, String> dup = Shortcuts.parse(Shortcuts.serialize(m) + "\nko=khong2");
        eq(dup.get("ko"), "khong2", "duplicate keeps last");

        eq(Shortcuts.find(back, "ko", "ko"), "không", "find lower");
        eq(Shortcuts.find(back, "Ko", "Ko"), "Không", "find capitalized");
        eq(Shortcuts.find(back, "KO", "KO"), "KHÔNG", "find upper");
        eq(Shortcuts.find(back, "ok", "ok"), null, "no match");
        eq(Shortcuts.find(back, "đc", "ddc"), "được", "match raw");
        eq(Shortcuts.find(back, "", ""), null, "empty word");
        eq(Shortcuts.matchCase("K", "không"), "Không", "single letter capital stays first-cap");

        Map<String, String> ci = Shortcuts.parse("ko=a\nKO=b");
        eq(ci.size(), 1, "case-insensitive duplicate collapses");
        eq(Shortcuts.find(ci, "ko", "ko"), "b", "case-insensitive duplicate keeps last");
        System.out.println(fail == 0 ? "ShortcutsTest: ALL OK" : "ShortcutsTest: " + fail + " failures");
        System.exit(fail == 0 ? 0 : 1);
    }
}
