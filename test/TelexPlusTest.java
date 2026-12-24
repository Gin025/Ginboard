import com.gin.ginboard.TelexPlus;
import com.gin.ginboard.VietEngine;

public class TelexPlusTest {
    static int fail = 0;

    static void eq(String got, String want, String m) {
        if (!want.equals(got)) { fail++; System.out.println("FAIL " + m + ": got " + got + " want " + want); }
    }

    static String type(String keys) {
        return VietEngine.process(TelexPlus.expand(keys), VietEngine.TELEX, true, false);
    }

    public static void main(String[] a) {
        eq(TelexPlus.expand("cc"), "ch", "cc");
        eq(TelexPlus.expand("gg"), "gi", "gg");
        eq(TelexPlus.expand("kk"), "kh", "kk");
        eq(TelexPlus.expand("nn"), "ng", "nn");
        eq(TelexPlus.expand("qq"), "qu", "qq");
        eq(TelexPlus.expand("pp"), "ph", "pp");
        eq(TelexPlus.expand("tt"), "th", "tt");
        eq(TelexPlus.expand("Cc"), "Ch", "Cc case");
        eq(TelexPlus.expand("TT"), "TH", "TT case");
        eq(TelexPlus.expand("ttt"), "tt", "triple undoes");
        eq(TelexPlus.expand("acc"), "acc", "only word start");
        eq(TelexPlus.expand("vacuum"), "vacuum", "uu after a vowel untouched");
        eq(type("ttuung"), "thương", "thương");
        eq(type("nnuwowif"), "người", "người");
        eq(type("ccaof"), "chào", "chào");
        eq(type("kkoong"), "không", "không");
        eq(type("ttuungf"), "thường", "thường");
        eq(type("nnuu"), "ngươ", "ngươ");
        eq(type("luuw"), "lưu", "Unikey lưu");
        eq(type("cuuws"), "cứu", "Unikey cứu");
        eq(type("uuw"), "ưu", "Unikey ưu");
        eq(type("huuw"), "hưu", "Unikey hưu");
        eq(type("cuuwf"), "cừu", "Unikey cừu");
        eq(type("muu"), "mươ", "uu alone");
        eq(VietEngine.processPlus("ttyl", VietEngine.TELEX, true, true, true), "ttyl", "strict keeps original keys for non-Vietnamese");
        eq(VietEngine.processPlus("ttuung", VietEngine.TELEX, true, true, true), "thương", "strict still expands Vietnamese");
        System.out.println(fail == 0 ? "TelexPlusTest: ALL OK" : "TelexPlusTest: " + fail + " failures");
        System.exit(fail == 0 ? 0 : 1);
    }
}
