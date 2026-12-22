import com.gin.ginboard.VietEngine;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.Normalizer;

public class DelTest {
    static int fail = 0;
    static final int T = VietEngine.TELEX;

    static void check(String name, boolean ok) {
        if (!ok) { fail++; System.out.println("FAIL " + name); }
    }

    public static void main(String[] a) throws Exception {
        VietEngine.Del d = VietEngine.deleteStep("Oojjj", "Ôjj", T, false, false);
        check("Ôjj -> REPROCESS pop", d.kind == VietEngine.DEL_REPROCESS && d.raw.equals("Oojj"));
        d = VietEngine.deleteStep("tieengs", "tiếng", T, false, false);
        check("tiếng -> REPROCESS target", d.kind == VietEngine.DEL_REPROCESS && d.raw.equals("tiến"));
        d = VietEngine.deleteStep("a", "a", T, false, false);
        check("a -> CLEAR", d.kind == VietEngine.DEL_CLEAR);

        boolean foundLiteral = false;
        for (String w : Files.readAllLines(Paths.get(a[0]), StandardCharsets.UTF_8)) {
            w = Normalizer.normalize(w.trim(), Normalizer.Form.NFC);
            if (w.length() < 2 || w.contains(" ")) continue;
            String keys = Sim.telex(w, true);
            String shown = VietEngine.process(keys, T, false, true);
            String target = shown.substring(0, shown.length() - 1);
            String pop = keys.substring(0, keys.length() - 1);
            if (!VietEngine.process(target, T, false, true).equals(target) && !VietEngine.process(pop, T, false, true).equals(target)) {
                d = VietEngine.deleteStep(keys, shown, T, false, true);
                check("LITERAL " + w, d.kind == VietEngine.DEL_LITERAL && d.text.equals(target));
                foundLiteral = true;
                break;
            }
        }
        check("found a LITERAL case", foundLiteral);
        System.out.println(fail == 0 ? "DelTest: ALL OK" : "DelTest: " + fail + " failures");
        System.exit(fail == 0 ? 0 : 1);
    }
}
