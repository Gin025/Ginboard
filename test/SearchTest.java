import com.gin.ginboard.SearchText;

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
        System.out.println(fail == 0 ? "SearchTest: ALL OK" : "SearchTest: " + fail + " failures");
        System.exit(fail == 0 ? 0 : 1);
    }
}
