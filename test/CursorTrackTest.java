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

    static boolean own(CursorTrack t, int at) {
        return t.own(at, at, 0, 0);
    }

    static void add(CursorTrack t, int d) {
        t.moved(d, 0, 0);
    }

    public static void main(String[] a) {
        CursorTrack t = new CursorTrack();
        t.start(0, 0);
        add(t, 1);
        add(t, 1);
        add(t, 0);
        add(t, 1);
        is("late echo 1", true, own(t, 1));
        is("late echo 2", true, own(t, 2));
        is("merged echo", true, own(t, 3));
        is("settled", true, own(t, 3));
        is("user tap", false, own(t, 1));
        is("follows tap", 1, t.pos());
        add(t, 1);
        is("after tap", true, own(t, 2));

        t.start(5, 5);
        add(t, 1);
        add(t, -2);
        add(t, 3);
        is("skipped echoes", true, own(t, 7));
        is("old echo is foreign", false, own(t, 6));

        t.start(0, 0);
        t.moved(1, 1, 0);
        t.moved(0, 0, 0);
        t.moved(1, 0, 0);
        t.moved(-1, 0, 0);
        t.moved(1, 1, 0);
        is("typed", true, t.own(1, 1, 1, 0));
        is("finished", true, t.own(1, 1, 0, 0));
        is("space", true, t.own(2, 2, 0, 0));
        is("deleted", true, t.own(1, 1, 0, 0));
        is("next word", true, t.own(2, 2, 1, 0));
        is("span taken away by the app", false, t.own(2, 2, 0, 0));

        t.start(0, 0);
        t.moved(1, 0, 100);
        t.moved(1, 0, 200);
        t.moved(-1, 0, 300);
        is("last report", true, t.own(1, 1, 0, 400));
        is("tap long after a skipped report", false, t.own(2, 2, 0, 5000));

        t = new CursorTrack();
        t.start(0, 0);
        is("nothing to wait for", false, t.overdue(0));
        t.moved(1, 0, 0);
        is("quick app: ask at once", true, t.overdue(1));
        for (int i = 1; i < 30; i++) {
            t.own(i, i, 0, i * 200);
            t.moved(1, 0, i * 200);
        }
        is("slow app: its report is just late", false, t.overdue(29 * 200 + 300));
        is("slow app: too late now", true, t.overdue(29 * 200 + 900));

        t.start(4, 7);
        is("selection has no position", -1, t.pos());
        add(t, 1);
        is("first report", false, own(t, 5));
        is("now known", 5, t.pos());

        t.start(3, 3);
        add(t, 1);
        is("selection is not ours", false, t.own(4, 6, 0, 0));
        is("unknown again", -1, t.pos());

        t.start(0, 0);
        for (int i = 0; i < 200; i++) add(t, 1);
        is("bounded", true, own(t, 200));
        t.start(1, 1);
        add(t, -5);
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
                add(c, d);
                if (d != 0) wire.addLast(real);
                while (wire.size() > r.nextInt(6)) {
                    int p = wire.removeFirst();
                    if (!own(c, p)) {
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
