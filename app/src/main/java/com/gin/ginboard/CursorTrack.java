package com.gin.ginboard;

import java.util.ArrayDeque;

public final class CursorTrack {
    private static final int MAX = 60;
    private static final long LIFE = 1000;
    private static final long CALM = 500;
    private static final long SOON = 150;

    private int pos = -1;
    private int span = 0;
    private boolean sure = false;
    private boolean range = false;
    private long edited = 0;
    private long lag = 0;
    private final ArrayDeque<long[]> due = new ArrayDeque<>();

    public void start(int selStart, int selEnd) {
        pos = Math.max(-1, Math.min(selStart, selEnd));
        range = selStart != selEnd;
        span = 0;
        sure = pos >= 0;
        due.clear();
    }

    public void doubt() {
        sure = false;
    }

    public void lost(long now) {
        start(-1, -1);
        edited = now;
    }

    public void moved(int delta, int newSpan, long now) {
        edited = now;
        if (pos < 0 || (delta == 0 && newSpan == span)) return;
        range = false;
        pos = Math.max(0, pos + delta);
        span = newSpan;
        due.addLast(new long[]{pos, span, now});
        while (due.size() > MAX) due.removeFirst();
    }

    public boolean own(int selStart, int selEnd, int gotSpan, long now) {
        while (!due.isEmpty() && now - due.peekFirst()[2] > LIFE) due.removeFirst();
        int at = Math.min(selStart, selEnd);
        boolean wide = selStart != selEnd;
        if (at >= 0 && (!wide || gotSpan == 0 && span == 0)) {
            for (long[] d : due) {
                if (d[0] != at || d[1] != gotSpan) continue;
                lag = (lag * 3 + now - d[2]) / 4;
                while (due.removeFirst() != d) ;
                if (due.isEmpty()) range = wide;
                return true;
            }
            if (at == pos && gotSpan == span) {
                range = wide;
                return true;
            }
        }
        start(selStart, selEnd);
        if (now - edited <= CALM) sure = false;
        return false;
    }

    public boolean waiting() {
        return !due.isEmpty();
    }

    public boolean overdue(long now) {
        return !due.isEmpty() && now - due.peekFirst()[2] > Math.max(SOON, lag * 3);
    }

    public int pos() {
        return pos;
    }

    public boolean sure() {
        return sure && !range;
    }

    public boolean ranged() {
        return range;
    }

    public void collapse() {
        range = false;
    }
}
