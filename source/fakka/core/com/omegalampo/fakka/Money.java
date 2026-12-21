package com.omegalampo.fakka;

import java.util.ArrayList;
import java.util.List;

/** Money helpers. Everything is stored as integer piastres so no rounding drift. */
public final class Money {
    /** Notes and coins in circulation, biggest first, in piastres. */
    private static final int[] CASH = {20000, 10000, 5000, 2000, 1000, 500, 100, 50};

    private Money() {}

    /** "10" / "7.5" / "12.25" - Latin digits.
     *  Arabic-Indic ١ is a bare stroke and ٠ a bare dot, so at display size a number reads as
     *  scattered marks; every amount in the app uses one system, and it is this one. */
    public static String fmt(int piasters) { return fmtLatin(piasters); }

    /** Latin-digit form, used internally and for parsing. */
    public static String fmtLatin(int piasters) {
        if (piasters % 100 == 0) return Integer.toString(piasters / 100);
        if (piasters % 10 == 0) {
            int whole = piasters / 100, frac = (piasters % 100) / 10;
            return whole + "." + frac;
        }
        int whole = piasters / 100, frac = piasters % 100;
        String f = Integer.toString(frac);
        if (f.length() == 1) f = "0" + f;
        return whole + "." + f;
    }

    /** "١٠ جنيه" */
    public static String egp(int piasters) {
        return fmt(piasters) + " جنيه";
    }

    /** Splits an amount into the fewest notes/coins, e.g. 3000 -> "20 + 10". */
    public static String breakdown(int piasters) {
        if (piasters <= 0) return "";
        List<String> parts = new ArrayList<>();
        int left = piasters;
        for (int c : CASH) {
            int n = left / c;
            if (n > 0) {
                left -= n * c;
                String one = fmt(c);
                if (n == 1) {
                    parts.add(one);
                } else if (n <= 3) {
                    for (int i = 0; i < n; i++) parts.add(one);
                } else {
                    parts.add(App.digits(Integer.toString(n)) + "x" + one);
                }
            }
        }
        if (left > 0) parts.add(fmt(left));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(" + ");
            sb.append(parts.get(i));
        }
        return sb.toString();
    }

    /** Parses a typed amount ("12", "7.5", "7.50") into piastres, or -1. */
    public static int parse(String s) {
        if (s == null) return -1;
        s = App.latin(s.trim());
        if (s.isEmpty() || s.equals(".")) return -1;
        int dot = s.indexOf('.');
        try {
            if (dot < 0) {
                if (s.length() > 6) return -1;
                return Integer.parseInt(s) * 100;
            }
            String a = s.substring(0, dot);
            String b = s.substring(dot + 1);
            if (b.length() > 2) b = b.substring(0, 2);
            while (b.length() < 2) b += "0";
            if (a.isEmpty()) a = "0";
            return Integer.parseInt(a) * 100 + Integer.parseInt(b);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
