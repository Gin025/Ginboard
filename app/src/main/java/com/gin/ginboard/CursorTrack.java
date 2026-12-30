package com.gin.ginboard;

import java.util.ArrayDeque;

public final class CursorTrack {
    private static final int MAX = 60;

    private int pos = -1;
    private final ArrayDeque<Integer> due = new ArrayDeque<>();

    public void start(int selStart, int selEnd) {
        pos = selStart >= 0 && selStart == selEnd ? selStart : -1;
        due.clear();
    }

    public void moved(int delta) {
        if (pos < 0 || delta == 0) return;
        pos = Math.max(0, pos + delta);
        due.addLast(pos);
        while (due.size() > MAX) due.removeFirst();
    }

    public boolean own(int selStart, int selEnd) {
        if (selStart == selEnd) {
            if (due.contains(selStart)) {
                while (due.removeFirst() != selStart) ;
                return true;
            }
            if (selStart == pos) return true;
        }
        start(selStart, selEnd);
        return false;
    }

    public boolean quiet() {
        return due.isEmpty();
    }

    public int pos() {
        return pos;
    }
}
