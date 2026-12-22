import com.gin.ginboard.SearchText;
import com.gin.ginboard.Contrast;

public class SearchTest {
    static int fail = 0;

    static void t(String title, String q, boolean want) {
        if (SearchText.matches(title, q) != want) {
            fail++;
            System.out.println("FAIL matches(\"" + title + "\", \"" + q + "\") != " + want);
        }
    }

    public static void main(String[] a) {
        t("Đặt dấu", "dat", true);
        t("Đặt dấu", "đặt", true);
        t("Bộ nhớ tạm", "bo nho", true);
        t("Rung", "RUNG", true);
        t("Rung", "ru ng", false);
        t("Rung", "", false);
        if (!SearchText.hit("Bộ nhớ tạm", "Lưu ảnh", "bo nho")) { fail++; System.out.println("FAIL group title not searched"); }
        if (SearchText.hit("Bộ nhớ tạm", "Lưu ảnh", "rung")) { fail++; System.out.println("FAIL hit false positive"); }
        if (!SearchText.matches("Bộ nhớ tạm", "bo  nho")) { fail++; System.out.println("FAIL inner double space"); }
        int white = 0xFFFFFFFF, dark = 0xFF1E1E1E;
        int[] acc = {0xFFFF9F0A, 0xFF32C5D2, 0xFF4CAF50, 0xFF34C759, 0xFFF0524A, 0xFF4E8BF5};
        for (int c : acc) {
            double r = Contrast.ratio(Contrast.readable(c, white), white);
            if (r < 4.5) { fail++; System.out.println("FAIL contrast " + Integer.toHexString(c) + " on white = " + r); }
        }
        if (Contrast.readable(0xFFFF9F0A, dark) != 0xFFFF9F0A) { fail++; System.out.println("FAIL dark should keep color"); }
        System.out.println(fail == 0 ? "SearchTest: ALL OK" : "SearchTest: " + fail + " failures");
        System.exit(fail == 0 ? 0 : 1);
    }
}
