import com.gin.ginboard.VietEngine;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.Normalizer;
import java.util.*;

public class EnTest {
    static final Set<String> OK = new HashSet<>(Arrays.asList("daddy", "dodd", "renee", "veneer", "ariz"));

    static String plain(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    public static void main(String[] a) throws Exception {
        int bad = 0, n = 0, same = 0;
        for (boolean strict : new boolean[]{false, true}) {
            for (String l : Files.readAllLines(Paths.get(a[0]), StandardCharsets.UTF_8)) {
                String w = l.trim();
                if (!w.matches("[a-z]{2,}") || OK.contains(w)) continue;
                n++;
                String r = VietEngine.process(w, VietEngine.TELEX, false, strict);
                if (r.equals(w)) {
                    same++;
                    continue;
                }
                boolean marked = !r.equals(plain(r)) || r.contains("đ");
                boolean doubled = w.matches(".*(ss|ff|rr|xx|jj|ww|ddd|aaa|eee|ooo).*");
                if (!marked && !doubled) {
                    bad++;
                    System.out.println("MAT CHU " + (strict ? "strict " : "") + w + " -> " + r);
                }
            }
        }
        System.out.println(bad == 0 ? "EnTest: ALL OK (" + same + "/" + n + " unchanged)" : "EnTest: " + bad + " words lose letters");
        System.exit(bad == 0 ? 0 : 1);
    }
}
