package com.gin.ginboard;

public final class BgImage {
    private BgImage() {
    }

    public static int[] cropRect(int sw, int sh, int dw, int dh) {
        if (sw <= 0 || sh <= 0 || dw <= 0 || dh <= 0) return new int[]{0, 0, Math.max(sw, 0), Math.max(sh, 0)};
        double scale = Math.max((double) dw / sw, (double) dh / sh);
        int cw = Math.min(sw, (int) Math.round(dw / scale));
        int ch = Math.min(sh, (int) Math.round(dh / scale));
        return new int[]{(sw - cw) / 2, (sh - ch) / 2, cw, ch};
    }

    public static int exifDegrees(int orientation) {
        switch (orientation) {
            case 6: return 90;
            case 3: return 180;
            case 8: return 270;
            default: return 0;
        }
    }

    public static int dimMul(int pct) {
        int v = 255 * (100 - Math.max(0, Math.min(pct, 100))) / 100;
        return (v << 16) | (v << 8) | v;
    }

    public static void dim(int[] px, int pct) {
        if (pct <= 0) return;
        int k = 100 - Math.min(pct, 100);
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int r = ((c >> 16) & 255) * k / 100, g = ((c >> 8) & 255) * k / 100, b = (c & 255) * k / 100;
            px[i] = (c & 0xFF000000) | (r << 16) | (g << 8) | b;
        }
    }

    public static void blur(int[] px, int w, int h, int r) {
        if (r <= 0 || w <= 0 || h <= 0) return;
        int[] tmp = new int[px.length];
        for (int pass = 0; pass < 2; pass++) {
            line(px, tmp, w, h, r, true);
            line(tmp, px, w, h, r, false);
        }
    }

    private static void line(int[] src, int[] dst, int w, int h, int r, boolean horiz) {
        int n = horiz ? w : h, lines = horiz ? h : w, win = 2 * r + 1;
        for (int l = 0; l < lines; l++) {
            int sr = 0, sg = 0, sb = 0;
            for (int i = -r; i <= r; i++) {
                int c = src[idx(l, clamp(i, n), w, horiz)];
                sr += (c >> 16) & 255; sg += (c >> 8) & 255; sb += c & 255;
            }
            for (int i = 0; i < n; i++) {
                int at = idx(l, i, w, horiz);
                dst[at] = (src[at] & 0xFF000000) | ((sr / win) << 16) | ((sg / win) << 8) | (sb / win);
                int out = src[idx(l, clamp(i - r, n), w, horiz)];
                int in = src[idx(l, clamp(i + r + 1, n), w, horiz)];
                sr += ((in >> 16) & 255) - ((out >> 16) & 255);
                sg += ((in >> 8) & 255) - ((out >> 8) & 255);
                sb += (in & 255) - (out & 255);
            }
        }
    }

    private static int clamp(int i, int n) {
        return i < 0 ? 0 : (i >= n ? n - 1 : i);
    }

    private static int idx(int l, int i, int w, boolean horiz) {
        return horiz ? l * w + i : i * w + l;
    }
}
