import com.gin.ginboard.TelexPlus;
import com.gin.ginboard.VietEngine;

public class TelexPlusTest {
    static int fail = 0;

    static void eq(String got, String want, String m) {
        if (!want.equals(got)) { fail++; System.out.println("FAIL " + m + ": got " + got + " want " + want); }
    }

    static String type(String keys) {
        StringBuilder raw = new StringBuilder();
        for (char c : keys.toCharArray()) {
            raw.append(c);
            String r = TelexPlus.apply(raw.toString());
            raw.setLength(0);
            raw.append(r);
        }
        return VietEngine.process(raw.toString(), VietEngine.TELEX, true, false);
    }

    public static void main(String[] a) {
        eq(TelexPlus.apply("cc"), "ch", "cc");
        eq(TelexPlus.apply("gg"), "gi", "gg");
        eq(TelexPlus.apply("kk"), "kh", "kk");
        eq(TelexPlus.apply("nn"), "ng", "nn");
        eq(TelexPlus.apply("qq"), "qu", "qq");
        eq(TelexPlus.apply("pp"), "ph", "pp");
        eq(TelexPlus.apply("tt"), "th", "tt");
        eq(TelexPlus.apply("Cc"), "Ch", "Cc case");
        eq(TelexPlus.apply("TT"), "TH", "TT case");
        eq(TelexPlus.apply("ac"), "ac", "no change");
        eq(TelexPlus.apply("acc"), "acc", "only word start");
        eq(TelexPlus.apply("muu"), "muwow", "uu");
        eq(type("ttuung"), "thương", "type thương: " + type("ttuung"));
        eq(type("nnuwowif"), "người", "type người");
        eq(type("ccaof"), "chào", "type chào");
        eq(type("kkoong"), "không", "type không");
        eq(type("ttuungf"), "thường", "type thường"); eq(type("nnuu"), "ngươ", "type ngươ");
        System.out.println(fail == 0 ? "TelexPlusTest: ALL OK" : "TelexPlusTest: " + fail + " failures");
        System.exit(fail == 0 ? 0 : 1);
    }
}
