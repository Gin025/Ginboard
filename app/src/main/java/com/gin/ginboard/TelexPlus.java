package com.gin.ginboard;

public final class TelexPlus {
    private TelexPlus() {
    }

    private static final String FROM = "cgknqpt";
    private static final String[] TO = {"h", "i", "h", "g", "u", "h", "h"};

    public static String apply(String raw) {
        int n = raw.length();
        if (n == 2) {
            char a = raw.charAt(0), b = raw.charAt(1);
            int i = FROM.indexOf(Character.toLowerCase(a));
            if (i >= 0 && Character.toLowerCase(a) == Character.toLowerCase(b)) {
                String t = TO[i];
                return a + (Character.isUpperCase(b) ? t.toUpperCase() : t);
            }
        }
        if (n >= 2 && Character.toLowerCase(raw.charAt(n - 1)) == 'u' && Character.toLowerCase(raw.charAt(n - 2)) == 'u') {
            boolean up = Character.isUpperCase(raw.charAt(n - 1));
            return raw.substring(0, n - 1) + (up ? "WOW" : "wow");
        }
        return raw;
    }
}
