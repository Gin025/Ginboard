import com.gin.ginboard.CursorTrack;
import java.util.*;

public class CursorTrackTest {
    static int fail = 0;

    static void is(String name, Object want, Object got) {
        if (!want.equals(got)) {
            fail++;
            System.out.println("FAIL " + name + ": " + got + " (want " + want + ")");
        }
    }

    public static void main(String[] a) {
        CursorTrack t = new CursorTrack();
        t.start(0, 0);
        t.moved(1);
        t.moved(1);
        t.moved(0);
        t.moved(1);
        is("late echo 1", true, t.own(1, 1));
        is("late echo 2", true, t.own(2, 2));
        is("merged echo", true, t.own(3, 3));
        is("settled", true, t.own(3, 3));
        is("user tap", false, t.own(1, 1));
        is("follows tap", 1, t.pos());
        t.moved(1);
        is("after tap", true, t.own(2, 2));

        t.start(5, 5);
        t.moved(1);
        t.moved(-2);
        t.moved(3);
        is("skipped echoes", true, t.own(7, 7));
        is("old echo is foreign", false, t.own(6, 6));

        t.start(2, 2);
        t.moved(0);
        is("same length edit waits for nothing", true, t.quiet());
        t.moved(1);
        is("waiting", false, t.quiet());
        is("echo", true, t.own(3, 3));
        is("nothing left", true, t.quiet());

        t.start(4, 7);
        is("selection has no position", -1, t.pos());
        t.moved(1);
        is("first report", false, t.own(5, 5));
        is("now known", 5, t.pos());

        t.start(3, 3);
        t.moved(1);
        is("selection is not ours", false, t.own(4, 6));
        is("unknown again", -1, t.pos());

        t.start(0, 0);
        for (int i = 0; i < 200; i++) t.moved(1);
        is("bounded", true, t.own(200, 200));
        t.start(1, 1);
        t.moved(-5);
        is("never negative", 0, t.pos());

        Random r = new Random(7);
        for (int round = 0; round < 2000; round++) {
            CursorTrack c = new CursorTrack();
            int real = r.nextInt(50);
            c.start(real, real);
            ArrayDeque<Integer> wire = new ArrayDeque<>();
            for (int i = 0; i < 40; i++) {
                int d = r.nextInt(4) == 0 ? -Math.min(real, 1 + r.nextInt(3)) : 1 + r.nextInt(3);
                real += d;
                c.moved(d);
                if (d != 0 && r.nextInt(3) > 0) wire.addLast(real);
                while (wire.size() > r.nextInt(6)) {
                    int p = wire.removeFirst();
                    if (!c.own(p, p)) {
                        fail++;
                        System.out.println("FAIL own edit taken as a tap, round " + round);
                        round = 2000;
                        i = 40;
                        break;
                    }
                }
            }
        }
        System.out.println(fail == 0 ? "CursorTrackTest: ALL OK" : "CursorTrackTest: " + fail + " failures");
        System.exit(fail == 0 ? 0 : 1);
    }
}
