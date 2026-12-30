import com.gin.ginboard.VietEngine;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.Normalizer;
import java.util.*;

public class OrderTest {
    static String[] orders(String w) {
        StringBuilder end = new StringBuilder(), mid = new StringBuilder(), plain = new StringBuilder(), early = new StringBuilder();
        String tone = "", hats = "";
        for (char ch : w.toCharArray()) {
            String d = Normalizer.normalize(String.valueOf(ch), Normalizer.Form.NFD);
            char x = d.charAt(0);
            String k = String.valueOf(x), h = "", t = "";
            for (char m : d.substring(1).toCharArray()) {
                if (m == '\u0302') h = "" + x;
                else if (m == '\u0306' || m == '\u031B') h = "w";
                else t += "sfrxj".charAt("\u0301\u0300\u0309\u0303\u0323".indexOf(m));
            }
            if (ch == 'đ') {
                k = "d";
                h = "d";
            }
            end.append(k).append(h);
            mid.append(k).append(h).append(t);
            plain.append(k);
            early.append(k).append(t).append(h);
            hats += h;
            tone += t;
        }
        hats = hats.replace("ww", "w");
        return new String[]{end + tone, mid.toString(), plain + hats + tone, plain + tone + hats, early.toString()};
    }

    public static void main(String[] a) throws Exception {
        Set<String> known = new HashSet<>();
        for (String l : Files.readAllLines(Paths.get(a[1]), StandardCharsets.UTF_8)) known.add(l.split("\t")[2].toLowerCase());
        known.addAll(Arrays.asList("đôla"));
        int ok = 0, bad = 0;
        for (boolean strict : new boolean[]{false, true}) for (String w : Sim.words(a[0])) {
            w = w.toLowerCase();
            if (!Normalizer.normalize(w, Normalizer.Form.NFD).matches(".*[aeiouy].*")) continue;
            for (String keys : orders(w)) {
                String r = VietEngine.process(keys, VietEngine.TELEX, false, strict);
                if (!r.equals(w) && !VietEngine.process(keys, VietEngine.TELEX, true, strict).equals(w)) {
                    if (!known.contains(w)) {
                        bad++;
                        System.out.println("SAI " + keys + " -> " + r + " (" + w + ")");
                    }
                    continue;
                }
                ok++;
                if (strict) continue;
                boolean marked = false;
                for (int k = 1; k <= keys.length(); k++) {
                    String p = keys.substring(0, k);
                    boolean m = !VietEngine.process(p, VietEngine.TELEX, false, false).equals(p);
                    if (marked && !m) {
                        bad++;
                        System.out.println("NHAY CHU " + keys + " @" + k);
                        break;
                    }
                    marked = m;
                }
            }
        }
        System.out.println(bad == 0 ? "OrderTest: ALL OK (" + ok + ")" : "OrderTest: " + bad + " problems");
        System.exit(bad == 0 ? 0 : 1);
    }
}
