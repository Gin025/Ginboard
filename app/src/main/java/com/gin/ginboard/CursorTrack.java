package com.gin.ginboard;

import java.util.ArrayDeque;

public final class CursorTrack {
    private static final int MAX = 60;
    private static final long LIFE = 1000;
    private static final long CALM = 500;
    private static final long SLOW = 50;

    private int pos = -1;
    private int span = 0;
    private boolean sure = false;
    private long edited = 0;
    private long lag = 0;
    private final ArrayDeque<long[]> due = new ArrayDeque<>();

    public void start(int selStart, int selEnd) {
        pos = selStart >= 0 && selStart == selEnd ? selStart : -1;
        span = 0;
        sure = pos >= 0;
        due.clear();
    }

    public void lost(long now) {
        start(-1, -1);
        edited = now;
    }

    public void moved(int delta, int newSpan, long now) {
        edited = now;
        if (pos < 0 || (delta == 0 && newSpan == span)) return;
        pos = Math.max(0, pos + delta);
        span = newSpan;
        due.addLast(new long[]{pos, span, now});
        while (due.size() > MAX) due.removeFirst();
    }

    public boolean own(int selStart, int selEnd, int gotSpan, long now) {
        while (!due.isEmpty() && now - due.peekFirst()[2] > LIFE) due.removeFirst();
        if (selStart == selEnd) {
            for (long[] d : due) {
                if (d[0] != selStart || d[1] != gotSpan) continue;
                lag = (lag * 3 + now - d[2]) / 4;
                while (due.removeFirst() != d) ;
                return true;
            }
            if (selStart == pos && gotSpan == span) return true;
        }
        start(selStart, selEnd);
        if (now - edited <= CALM) sure = false;
        return false;
    }

    public boolean overdue(long now) {
        if (due.isEmpty()) return false;
        return lag <= SLOW || now - due.peekFirst()[2] > lag * 3;
    }

    public int pos() {
        return pos;
    }

    public boolean sure() {
        return sure;
    }
}
