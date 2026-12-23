import com.gin.ginboard.EmojiSearch;
import java.util.Arrays;
import java.util.List;

public class EmojiSearchTest {
    static int fail = 0;

    static void ok(boolean c, String m) {
        if (!c) { fail++; System.out.println("FAIL " + m); }
    }

    public static void main(String[] a) {
        List<String> all = Arrays.asList("😀", "😂", "🐶", "❤️", "👍", "🇻🇳", "🏳️‍🌈");
        List<String> r = EmojiSearch.search("cuoi", all, 40);
        ok(r.contains("😂") && r.contains("😀"), "cuoi -> laughing " + r);
        ok(!r.contains("🐶"), "cuoi not dog");
        ok(EmojiSearch.search("tim", all, 40).contains("❤️"), "tim -> heart");
        ok(EmojiSearch.search("HEART", all, 40).contains("❤️"), "english heart");
        ok(EmojiSearch.search("chó", all, 40).contains("🐶"), "cho with accent -> dog");
        ok(EmojiSearch.search("", all, 40).isEmpty(), "empty query");
        ok(EmojiSearch.search("   ", all, 40).isEmpty(), "blank query");
        ok(EmojiSearch.search("cuoi nuoc mat", all, 40).equals(Arrays.asList("😂")), "multi-token " + EmojiSearch.search("cuoi nuoc mat", all, 40));
        ok(EmojiSearch.search("%$#", all, 40).isEmpty(), "junk query");
        ok(EmojiSearch.search("face", all, 1).size() == 1, "limit");
        List<String> vn = EmojiSearch.search("viet nam", all, 40);
        ok(vn.contains("🇻🇳"), "flag vn " + vn);
        System.out.println(fail == 0 ? "EmojiSearchTest: ALL OK" : "EmojiSearchTest: " + fail + " failures");
        System.exit(fail == 0 ? 0 : 1);
    }
}
