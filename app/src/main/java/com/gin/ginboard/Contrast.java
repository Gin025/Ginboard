package com.gin.ginboard;

public final class Contrast {
    private Contrast() {
    }

    private static double lin(int v) {
        double c = v / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    static double lum(int c) {
        return 0.2126 * lin((c >> 16) & 255) + 0.7152 * lin((c >> 8) & 255) + 0.0722 * lin(c & 255);
    }

    public static double ratio(int a, int b) {
        double x = lum(a), y = lum(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    public static int readable(int fg, int bg) {
        if (ratio(fg, bg) >= 4.5) return fg;
        boolean darken = lum(bg) > 0.5;
        int c = fg;
        for (int i = 0; i < 40 && ratio(c, bg) < 4.5; i++) {
            int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
            if (darken) {
                r = r * 9 / 10; g = g * 9 / 10; b = b * 9 / 10;
            } else {
                r += (255 - r) / 10 + 1; g += (255 - g) / 10 + 1; b += (255 - b) / 10 + 1;
                r = Math.min(r, 255); g = Math.min(g, 255); b = Math.min(b, 255);
            }
            c = (fg & 0xFF000000) | (r << 16) | (g << 8) | b;
        }
        return c;
    }
}
