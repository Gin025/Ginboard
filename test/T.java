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

    static void s(String raw, String want) {
        String got = VietEngine.process(raw, VietEngine.TELEX, false, true);
        if (!got.equals(want)) {
            fail++;
            System.out.println("FAIL strict " + raw + " -> " + got + " (want " + want + ")");
        }
    }

    public static void main(String[] a) {
        int T = VietEngine.TELEX, V = VietEngine.VNI;
        t("vieetj", T, false, "việt");
        t("thuowr", T, false, "thuở");
        t("nguowif", T, false, "người");
        t("vndd", T, false, "vnđ");
        t("Ddawks", T, false, "Đắk");
        t("www", T, false, "www");
        t("wwww", T, false, "wwww");
        t("ww", T, false, "w");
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
        t("lazada", T, false, "lazada");
        s("lazada", "lazada");
        t("Lazada", T, false, "Lazada");
        s("Lazada", "Lazada");
        t("canada", T, false, "canada");
        s("canada", "canada");
        t("banana", T, false, "banana");
        s("banana", "banana");
        t("panama", T, false, "panama");
        s("panama", "panama");
        t("delete", T, false, "delete");
        s("delete", "delete");
        t("deleted", T, false, "deleted");
        s("deleted", "deleted");
        t("dedicated", T, false, "dedicated");
        s("dedicated", "dedicated");
        t("element", T, false, "element");
        s("element", "element");
        t("release", T, false, "release");
        s("release", "release");
        t("order", T, false, "order");
        t("cases", T, false, "cases");
        t("between", T, false, "between");
        t("uses", T, false, "uses");
        t("results", T, false, "results");
        t("jesus", T, false, "jesus");
        t("believe", T, false, "believe");
        t("cheese", T, false, "cheese");
        t("former", T, false, "former");
        t("needed", T, false, "needed");
        t("remember", T, false, "remember");
        t("tests", T, false, "tests");
        t("aaa", T, false, "aa");
        t("canaa", T, false, "cana");
        t("dataj", T, false, "dật");
        t("cana", T, false, "cân");
        t("tieng", T, false, "tieng");
        t("tienges", T, false, "tiếng");
        t("dand", T, false, "đan");
        t("dangd", T, false, "đang");
        t("dadd", T, false, "dad");
        String[][] drawn = {{"quasaa", "quáa"}, {"quasaaa", "quáaa"}, {"quasaaaa", "quáaaa"}, {"QUASAAA", "QUÁAA"}, {"dajaaa", "dạaa"},
                {"nefeee", "nèee"}, {"nheseee", "nhéee"}, {"mejeeee", "mẹeee"}, {"roofoo", "rồoo"}, {"roofooo", "rồooo"}, {"beeseee", "bếeee"},
                {"trowifiii", "trờiiii"}, {"owiiii", "ơiiii"}, {"ddejpppp", "đẹpppp"}, {"khoongggg", "khôngggg"}, {"lanhjhh", "lạnhhh"},
                {"nhaaaa", "nhaaa"}, {"ddiiii", "điiii"}, {"uwfmmm", "ừmmm"}, {"hahaaa", "hahaaa"}, {"huhuuu", "huhuuu"}};
        for (String[] p : drawn) t(p[0], T, false, p[1]);
        for (String w : "geese reese cheese roofo beese quasaan referee refereed".split(" ")) t(w, T, false, w);
        String[][] short1 = {{"DDHDDN", "ĐHĐN"}, {"ddhddn", "đhđn"}, {"DDHBKDDN", "ĐHBKĐN"}, {"DDHSPKT", "ĐHSPKT"}, {"SDDT", "SĐT"},
                {"HDDND", "HĐND"}, {"HDDQT", "HĐQT"}, {"TPDDN", "TPĐN"}, {"ddhd", "đhd"}, {"ddt", "đt"}, {"ddc", "đc"}, {"dcd", "đc"},
                {"dadd", "dad"}, {"ddd", "dd"}, {"dddd", "ddd"}};
        for (String[] p : short1) {
            t(p[0], T, false, p[1]);
            s(p[0], p[1]);
        }
        t("D9HD9N", V, false, "ĐHĐN");
        for (String w : ("class glass press dress cross stress free speed street screen school blood floor show brown draw start story "
                + "sport smart staff matrix factor doctor basis crisis awkward downward arizona lorenzo quartz exceed esteem foresee monsoon").split(" ")) {
            t(w, T, false, w);
            s(w, w);
        }
        t("tieengse", T, false, "tiếnge");
        t("tieengsm", T, false, "tiếngm");
        t("tieengsmas", T, false, "tiếngmas");
        t("tieesngs", T, false, "tiếngs");
        t("ddangd", T, false, "đangd");
        t("ddieemrd", T, false, "điểmd");
        t("truowngw", T, false, "trươngw");
        t("cuarw", T, false, "cửa");
        t("cuarww", T, false, "củaw");
        t("hoiro", T, false, "hổi");
        t("hoiroo", T, false, "hỏio");
        t("tieengss", T, false, "tiêngs");
        t("boook", T, false, "book");
        t("tesst", T, false, "test");
        s("tesst", "test");
        s("cuarww", "cuarww");
        s("part", "part");
        s("tieengsm", "tieengsm");
        t("cacf", T, false, "cacf");
        t("tietr", T, false, "tietr");
        t("a166", V, false, "á6");
        System.out.println(fail == 0 ? "ALL OK" : fail + " failures");
        System.exit(fail == 0 ? 0 : 1);
    }
}
