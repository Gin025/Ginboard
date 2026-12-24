import com.gin.ginboard.UserDict;
import java.util.Arrays;
import java.util.List;

public class UserDictTest {
    static int fail = 0;

    static void ok(boolean c, String m) {
        if (!c) { fail++; System.out.println("FAIL " + m); }
    }

    public static void main(String[] a) {
        UserDict d = new UserDict();
        d.learn(null, "Đức");
        d.learn("Đức", "An");
        d.learn(null, "đức");
        d.learn("đức", "an");
        d.learn("cảm", "ơn");
        d.learn("cảm", "ơn");
        d.learn("cảm", "thấy");
        d.learn(null, "x");
        d.learn(null, "abc123");
        ok(d.prefix("đ", 3).equals(Arrays.asList("đức")), "prefix merges case, prefers lowercase " + d.prefix("đ", 3));
        ok(d.prefix("du", 3).equals(Arrays.asList("đức")), "prefix without accents " + d.prefix("du", 3));
        ok(d.next("cảm", 3).equals(Arrays.asList("ơn", "thấy")), "next ranked by count " + d.next("cảm", 3));
        ok(d.next("Cảm", 3).equals(Arrays.asList("ơn", "thấy")), "next case-insensitive");
        ok(d.next("an", 3).isEmpty(), "unknown prev");
        ok(d.prefix("x", 3).isEmpty(), "1-letter words not learned");
        ok(d.prefix("abc", 3).isEmpty(), "words with digits not learned");
        UserDict e = UserDict.parse(d.serialize());
        ok(e.prefix("đ", 3).equals(d.prefix("đ", 3)) && e.next("cảm", 3).equals(d.next("cảm", 3)), "roundtrip");
        ok(UserDict.parse(null).prefix("a", 3).isEmpty() && UserDict.parse("garbage\n\t\tx").prefix("a", 3).isEmpty(), "parse junk");
        UserDict big = new UserDict();
        for (int i = 0; i < 5000; i++) big.learn("t" + (char) ('a' + i % 26), "w" + Integer.toString(i, 26).replaceAll("[0-9]", "q"));
        ok(big.size() <= UserDict.MAX * 2, "capped " + big.size());
        UserDict once = new UserDict();
        once.learn(null, "typo");
        ok(once.prefix("ty", 3).isEmpty(), "word typed once is not suggested yet");
        once.learn(null, "typo");
        ok(once.prefix("ty", 3).equals(Arrays.asList("typo")), "typed twice is suggested");
        UserDict cap = new UserDict();
        cap.learn(null, "Hôm");
        cap.learn(null, "hôm");
        ok(cap.prefix("h", 3).equals(Arrays.asList("hôm")), "lowercase spelling preferred " + cap.prefix("h", 3));
        UserDict full = new UserDict();
        for (int i = 0; i < UserDict.MAX; i++) {
            String w = "w" + Integer.toString(i, 26).replaceAll("[0-9]", "q").replace('a', 'z');
            full.learn(null, w);
            full.learn(null, w);
        }
        full.learn(null, "moinhat");
        full.learn(null, "moinhat");
        ok(full.prefix("moin", 3).equals(Arrays.asList("moinhat")), "new word survives trim at cap " + full.prefix("moin", 3));
        System.out.println(fail == 0 ? "UserDictTest: ALL OK" : "UserDictTest: " + fail + " failures");
        System.exit(fail == 0 ? 0 : 1);
    }
}
