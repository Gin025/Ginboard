import com.gin.ginboard.AutoFix;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

public class AutoFixTest {
    static int fail = 0;

    static void eq(Object got, Object want, String m) {
        if (want == null ? got != null : !want.equals(got)) { fail++; System.out.println("FAIL " + m + ": got " + got + " want " + want); }
    }

    public static void main(String[] a) {
        List<String> vi = Arrays.asList("là", "và", "có", "của", "được", "không", "những", "nhưng", "chào", "bạn", "học", "trường", "người", "tôi", "mình", "thích", "nhà", "cho", "chó", "ăn");
        AutoFix f = new AutoFix(vi, new HashSet<>(Arrays.asList("hello", "the", "keyboard")));
        eq(f.fix("hcào"), "chào", "transposition");
        eq(f.fix("bjạn"), "bạn", "extra neighbor letter");
        eq(f.fix("bạm"), "bạn", "neighbor substitution m~n");
        eq(f.fix("trườg"), "trường", "missing letter");
        eq(f.fix("ngươi"), null, "diacritic-only difference is not fixed");
        eq(f.fix("chào"), null, "correct word untouched");
        eq(f.fix("hello"), null, "english word untouched");
        eq(f.fix("ok"), null, "short word untouched");
        eq(f.fix("xyzw"), null, "no candidate");
        eq(f.fix("Hcào"), "Chào", "keeps first capital");
        eq(f.fix("HCÀO"), null, "all caps untouched");
        eq(new AutoFix(Arrays.asList("cat", "car"), new HashSet<>()).fix("caf"), null, "two equally close words: untouched");
        eq(f.fix("bạn1"), null, "digits untouched");
        f.addKnown("bjạn");
        eq(f.fix("bjạn"), null, "learned word untouched");
        java.util.List<String> many = new java.util.ArrayList<>();
        for (int i = 0; i < AutoFix.CANDIDATES; i++) many.add("w" + i);
        many.add("zebra");
        eq(new AutoFix(many, new HashSet<>()).fix("zebrs"), null, "rare dictionary words are never used as a fix");
        System.out.println(fail == 0 ? "AutoFixTest: ALL OK" : "AutoFixTest: " + fail + " failures");
        System.exit(fail == 0 ? 0 : 1);
    }
}
