package dev.donutstats;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

/** All recorded stats, bucketed per day and per hour. Saved to config/donutstats-data.json */
public final class Store {
    public enum Kind { MINED, SOLD, SOLD_MONEY, EARNED, SPENT, PROFIT, TP, PLAY }

    public static final class Day {
        public long[] mined = new long[24];
        public long[] sold = new long[24];
        public double[] soldMoney = new double[24];
        public double[] earned = new double[24];
        public double[] spent = new double[24];
        public long[] tp = new long[24];
        public long[] play = new long[24];
    }

    private static final Gson GSON = new GsonBuilder().create();
    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("donutstats-data.json"); }

    public Map<String, Day> days = new TreeMap<>();
    public Map<String, Long> minedBy = new HashMap<>();
    public Map<String, Long> soldBy = new HashMap<>();
    public Map<String, Double> soldMoneyBy = new HashMap<>();
    public Map<String, Long> tpBy = new HashMap<>();
    public List<double[]> balance = new ArrayList<>();
    public double lastBalance = -1;

    // ---------- persistence ----------
    public static Store load() {
        try {
            if (Files.exists(path())) {
                Store s = GSON.fromJson(Files.readString(path()), Store.class);
                if (s != null) { s.fix(); return s; }
            }
        } catch (Exception e) {
            DonutStatsMod.LOG.warn("Could not read stats file", e);
        }
        return new Store();
    }

    private void fix() {
        if (days == null) days = new TreeMap<>();
        if (minedBy == null) minedBy = new HashMap<>();
        if (soldBy == null) soldBy = new HashMap<>();
        if (soldMoneyBy == null) soldMoneyBy = new HashMap<>();
        if (tpBy == null) tpBy = new HashMap<>();
        if (balance == null) balance = new ArrayList<>();
        String cutoff = LocalDate.now().minusDays(120).toString();
        days.keySet().removeIf(k -> k.compareTo(cutoff) < 0);
    }

    public void save() {
        try {
            Files.createDirectories(path().getParent());
            Files.writeString(path(), GSON.toJson(this));
        } catch (Exception e) {
            DonutStatsMod.LOG.warn("Could not save stats", e);
        }
    }

    public void reset() {
        days.clear(); minedBy.clear(); soldBy.clear(); soldMoneyBy.clear(); tpBy.clear(); balance.clear();
        if (lastBalance >= 0) balance.add(new double[]{System.currentTimeMillis() / 1000.0, lastBalance});
        save();
    }

    public Path exportCsv() throws Exception {
        Path p = FabricLoader.getInstance().getConfigDir().resolve("donutstats-export.csv");
        StringBuilder sb = new StringBuilder("date,mined,items_sold,sales,earned,spent,profit,teleports,play_minutes\n");
        for (Map.Entry<String, Day> e : days.entrySet()) {
            LocalDate d = LocalDate.parse(e.getKey());
            sb.append(e.getKey()).append(',')
              .append((long) dayTotal(d, Kind.MINED)).append(',')
              .append((long) dayTotal(d, Kind.SOLD)).append(',')
              .append(dayTotal(d, Kind.SOLD_MONEY)).append(',')
              .append(dayTotal(d, Kind.EARNED)).append(',')
              .append(dayTotal(d, Kind.SPENT)).append(',')
              .append(dayTotal(d, Kind.PROFIT)).append(',')
              .append((long) dayTotal(d, Kind.TP)).append(',')
              .append((long) dayTotal(d, Kind.PLAY) / 60).append('\n');
        }
        Files.writeString(p, sb.toString());
        return p;
    }

    // ---------- recording ----------
    private static int hour() { return LocalTime.now().getHour(); }

    private Day today() { return days.computeIfAbsent(LocalDate.now().toString(), k -> new Day()); }

    public void mined(String block) {
        today().mined[hour()]++;
        minedBy.merge(block, 1L, Long::sum);
    }

    public void sold(String item, long qty, double money) {
        Day d = today();
        int h = hour();
        d.sold[h] += qty;
        d.soldMoney[h] += money;
        soldBy.merge(item, qty, Long::sum);
        soldMoneyBy.merge(item, money, Double::sum);
    }

    public void teleport(String player) {
        today().tp[hour()]++;
        if (player != null && !player.isBlank()) tpBy.merge(player.toLowerCase(Locale.ROOT), 1L, Long::sum);
    }

    public void play(int seconds) { today().play[hour()] += seconds; }

    public void balance(double v) {
        if (v < 0 || v == lastBalance) return;
        if (lastBalance >= 0) {
            double delta = v - lastBalance;
            Day d = today();
            if (delta > 0) d.earned[hour()] += delta; else d.spent[hour()] -= delta;
        }
        balance.add(new double[]{System.currentTimeMillis() / 1000.0, v});
        lastBalance = v;
        double cutoff = System.currentTimeMillis() / 1000.0 - 10 * 86400.0;
        while (!balance.isEmpty() && (balance.size() > 6000 || balance.get(0)[0] < cutoff)) balance.remove(0);
    }

    // ---------- queries ----------
    public double[] hours(Day d, Kind k) {
        double[] r = new double[24];
        for (int i = 0; i < 24; i++) {
            r[i] = switch (k) {
                case MINED -> d.mined[i];
                case SOLD -> d.sold[i];
                case SOLD_MONEY -> d.soldMoney[i];
                case EARNED -> d.earned[i];
                case SPENT -> d.spent[i];
                case PROFIT -> d.earned[i] - d.spent[i];
                case TP -> d.tp[i];
                case PLAY -> d.play[i];
            };
        }
        return r;
    }

    public double dayTotal(LocalDate date, Kind k) {
        Day d = days.get(date.toString());
        if (d == null) return 0;
        double s = 0;
        for (double v : hours(d, k)) s += v;
        return s;
    }

    /** nDays <= 0 means all time. */
    public double total(Kind k, int nDays) {
        double s = 0;
        if (nDays <= 0) {
            for (Day d : days.values()) for (double v : hours(d, k)) s += v;
            return s;
        }
        for (int i = 0; i < nDays; i++) s += dayTotal(LocalDate.now().minusDays(i), k);
        return s;
    }

    public double[] hourlyToday(Kind k) {
        Day d = days.get(LocalDate.now().toString());
        return d == null ? new double[24] : hours(d, k);
    }

    public double[] dailySeries(Kind k, int n) {
        double[] r = new double[n];
        for (int i = 0; i < n; i++) r[n - 1 - i] = dayTotal(LocalDate.now().minusDays(i), k);
        return r;
    }

    public double[] cumulativeToday(Kind k) {
        double[] h = hourlyToday(k);
        int now = hour();
        double[] r = new double[now + 2];
        double c = 0;
        for (int i = 0; i <= now; i++) { c += h[i]; r[i + 1] = c; }
        return r;
    }

    public double[] cumulativeDaily(Kind k, int n) {
        double[] r = new double[n + 1];
        double c = 0;
        for (int i = 0; i < n; i++) { c += dayTotal(LocalDate.now().minusDays(n - 1 - i), k); r[i + 1] = c; }
        return r;
    }

    public double[] balanceSeries(int n, long spanSec) {
        if (balance.isEmpty() || n < 2) return new double[0];
        double now = System.currentTimeMillis() / 1000.0;
        double[] r = new double[n];
        int idx = 0;
        double cur = balance.get(0)[1];
        for (int i = 0; i < n; i++) {
            double t = now - spanSec + spanSec * (i / (double) (n - 1));
            while (idx < balance.size() && balance.get(idx)[0] <= t) { cur = balance.get(idx)[1]; idx++; }
            r[i] = cur;
        }
        return r;
    }

    public static List<Map.Entry<String, Long>> top(Map<String, Long> m, int n) {
        List<Map.Entry<String, Long>> l = new ArrayList<>(m.entrySet());
        l.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
        return l.size() > n ? l.subList(0, n) : l;
    }
}
