package com.gin.ginboard;

public final class TelexPlus {
    private TelexPlus() {
    }

    private static final String FROM = "cgknqpt";
    private static final String[] TO = {"h", "i", "h", "g", "u", "h", "h"};
    private static final String VOWELS = "aeiouy";

    public static String expand(String raw) {
        String s = raw;
        int n = s.length();
        if (n >= 2) {
            char a = s.charAt(0), b = s.charAt(1);
            int i = FROM.indexOf(Character.toLowerCase(a));
            if (i >= 0 && Character.toLowerCase(a) == Character.toLowerCase(b)) {
                if (n >= 3 && Character.toLowerCase(s.charAt(2)) == Character.toLowerCase(a)) {
                    s = s.substring(0, 2) + s.substring(3);
                    return s;
                }
                String t = TO[i];
                s = a + (Character.isUpperCase(b) ? t.toUpperCase() : t) + s.substring(2);
            }
        }
        n = s.length();
        for (int k = 0; k + 1 < n; k++) {
            char c = Character.toLowerCase(s.charAt(k));
            if (VOWELS.indexOf(c) >= 0 && c != 'u') return s;
            if (c == 'u') {
                if (Character.toLowerCase(s.charAt(k + 1)) != 'u') return s;
                if (k + 2 < n && Character.toLowerCase(s.charAt(k + 2)) == 'w') return s;
                if (k + 2 < n && Character.toLowerCase(s.charAt(k + 2)) == 'u') return s;
                boolean up = Character.isUpperCase(s.charAt(k + 1));
                return s.substring(0, k + 1) + (up ? "WOW" : "wow") + s.substring(k + 2);
            }
        }
        return s;
    }
}
