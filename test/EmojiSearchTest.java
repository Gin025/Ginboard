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
        List<String> noisy = Arrays.asList("😀", "😅", "😵", "👻", "🐔", "🐶", "🎮");
        List<String> ma = EmojiSearch.search("ma", noisy, 40);
        ok(!ma.isEmpty() && ma.get(0).equals("👻"), "ma -> ghost first " + ma);
        ok(!EmojiSearch.search("ga", noisy, 40).contains("😅"), "ga not ngai " + EmojiSearch.search("ga", noisy, 40));
        List<String> cho = EmojiSearch.search("cho", noisy, 40);
        ok(!cho.isEmpty() && cho.get(0).equals("🐶"), "cho -> dog first " + cho);
        ok(EmojiSearch.search(",", all, 40).isEmpty(), "comma junk");
        ok(EmojiSearch.search("-", all, 40).isEmpty(), "dash junk");
        ok("🐶".equals(EmojiSearch.exact("chó", noisy)), "exact cho -> dog " + EmojiSearch.exact("chó", noisy));
        ok(EmojiSearch.exact("ch", noisy) == null, "exact needs whole word");
        ok(EmojiSearch.exact("", noisy) == null, "exact empty");
        List<String> full = Arrays.asList("😀", "🍀", "😣", "😶", "💥", "👻", "🤓", "⚽", "😂", "👌", "🦁", "🐵", "🐶", "❤️", "🐱");
        for (String w : new String[]{"là", "có", "co", "không", "và", "mà", "một", "đã", "ra", "được", "từ", "khi", "nào", "mất", "cho", "ơi"})
            ok(EmojiSearch.exact(w, full) == null, "no emoji for common word " + w + " -> " + EmojiSearch.exact(w, full));
        ok("🐶".equals(EmojiSearch.exact("Chó", full)), "Chó -> dog");
        ok("❤️".equals(EmojiSearch.exact("tim", full)), "tim -> heart");
        ok("🐱".equals(EmojiSearch.exact("mèo", full)), "mèo -> cat");
        ok("👻".equals(EmojiSearch.exact("ma", full)), "ma -> ghost");
        System.out.println(fail == 0 ? "EmojiSearchTest: ALL OK" : "EmojiSearchTest: " + fail + " failures");
        System.exit(fail == 0 ? 0 : 1);
    }
}
