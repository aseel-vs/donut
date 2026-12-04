package dev.donutstats;

import java.util.Locale;

public final class Fmt {
    private Fmt() {}

    public static String compact(double v) {
        double a = Math.abs(v);
        String s;
        if (a >= 1e12) s = trim(a / 1e12) + "T";
        else if (a >= 1e9) s = trim(a / 1e9) + "B";
        else if (a >= 1e6) s = trim(a / 1e6) + "M";
        else if (a >= 1e4) s = trim(a / 1e3) + "K";
        else s = String.format(Locale.ROOT, "%,.0f", a);
        return (v < 0 ? "-" : "") + s;
    }

    private static String trim(double x) {
        String s = x < 10 ? String.format(Locale.ROOT, "%.2f", x)
                : x < 100 ? String.format(Locale.ROOT, "%.1f", x)
                : String.format(Locale.ROOT, "%.0f", x);
        if (s.contains(".")) {
            s = s.replaceAll("0+$", "");
            if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        }
        return s;
    }

    public static String money(double v) {
        return (v < 0 ? "-" : "") + "$" + compact(Math.abs(v));
    }

    public static String signedMoney(double v) {
        return (v > 0 ? "+" : "") + money(v);
    }

    public static String duration(long sec) {
        if (sec < 60) return sec + "s";
        long h = sec / 3600, m = (sec % 3600) / 60;
        return h > 0 ? h + "h " + m + "m" : m + "m";
    }

    /** Parses "1,234.5", "2.5K", "3M", "1.2B" ... */
    public static double parse(String raw) {
        if (raw == null) return 0;
        String s = raw.trim().replace(",", "").replace(" ", "");
        if (s.isEmpty()) return 0;
        double mult = 1;
        char c = Character.toLowerCase(s.charAt(s.length() - 1));
        switch (c) {
            case 'k' -> mult = 1e3;
            case 'm' -> mult = 1e6;
            case 'b' -> mult = 1e9;
            case 't' -> mult = 1e12;
            default -> { }
        }
        if (mult != 1) s = s.substring(0, s.length() - 1);
        try {
            return Double.parseDouble(s) * mult;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** "deepslate_diamond_ore" -> "Deepslate Diamond Ore" */
    public static String pretty(String id) {
        StringBuilder sb = new StringBuilder();
        for (String part : id.replace(':', ' ').replace('_', ' ').split("\\s+")) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }
}
