import com.gin.ginboard.VietEngine;

public class T {
    static int fail = 0;

    static void t(String raw, int mode, boolean modern, String want) {
        String got = VietEngine.process(raw, mode, modern);
        if (!got.equals(want)) {
            fail++;
            System.out.println("FAIL " + raw + " -> " + got + " (want " + want + ")");
        }
    }

    public static void main(String[] a) {
        int T = VietEngine.TELEX, V = VietEngine.VNI;
        t("vieetj", T, false, "việt");
        t("thuowr", T, false, "thuở");
        t("nguowif", T, false, "người");
        t("vndd", T, false, "vnđ");
        t("Ddawks", T, false, "Đắk");
        t("www", T, false, "ww");
        t("aww", T, false, "aw");
        t("Vieetj", T, false, "Việt");
        t("VIEETJ", T, false, "VIỆT");
        t("nguwowif", T, false, "người");
        t("dduwowngf", T, false, "đường");
        t("hoaf", T, false, "hòa");
        t("hoaf", T, true, "hoà");
        t("tieengs", T, false, "tiếng");
        t("chaof", T, false, "chào");
        t("ass", T, false, "as");
        t("aaa", T, false, "aa");
        t("dd", T, false, "đ");
        t("ddd", T, false, "dd");
        t("w", T, false, "ư");
        t("ww", T, false, "w");
        t("uw", T, false, "ư");
        t("muaw", T, false, "mưa");
        t("muwa", T, false, "mưa");
        t("hoawcj", T, false, "hoặc");
        t("giuwx", T, false, "giữ");
        t("quas", T, false, "quá");
        t("gif", T, false, "gì");
        t("gias", T, false, "giá");
        t("thuyr", T, false, "thủy");
        t("thuyr", T, true, "thuỷ");
        t("khoer", T, false, "khỏe");
        t("cuar", T, false, "của");
        t("oans", T, false, "oán");
        t("chrome", T, false, "chrome");
        t("google", T, false, "gôgle");
        t("uowa", T, false, "ươa");
        t("facebook", T, false, "facebook");
        t("hello", T, false, "hello");
        t("tuyeenr", T, false, "tuyển");
        t("thuyeenf", T, false, "thuyền");
        t("nhieeuf", T, false, "nhiều");
        t("dduwowcj", T, false, "được");
        t("khoong", T, false, "không");
        t("luoon", T, false, "luôn");
        t("luonw", T, false, "lươn");
        t("tooi", T, false, "tôi");
        t("banj", T, false, "bạn");
        t("anh", T, false, "anh");
        t("emm", T, false, "emm");
        t("xinx", T, false, "xĩn");
        t("Ddaay", T, false, "Đây");
        t("gioowf", T, false, "giờ");
        t("ngayf", T, false, "ngày");
        t("trowif", T, false, "trời");
        t("vieejt", T, false, "việt");
        t("vietej", T, false, "việt");
        t("vie65t", V, false, "việt");
        t("nguo72i", V, false, "người");
        t("d9uo72ng", V, false, "đường");
        t("hoa2", V, false, "hòa");
        t("a11", V, false, "a1");
        t("tie61ng", V, false, "tiếng");
        t("an8", V, false, "ăn");
        t("hoc5", V, false, "học");
        t("việt".substring(0, 3) + "t", T, false, "việt");
        t("ngườ" + "i", T, false, "người");
        t("Việ" + "t", T, false, "Việt");
        t("hòa" + "n", T, false, "hoàn");
        t("đườn" + "g", T, false, "đường");
        System.out.println(fail == 0 ? "ALL OK" : fail + " failures");
        System.exit(fail == 0 ? 0 : 1);
    }
}
