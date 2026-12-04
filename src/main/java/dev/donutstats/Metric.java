package dev.donutstats;

/** One HUD card / stat. */
public enum Metric {
    BALANCE("Balance", null, Range.NOW),
    PROFIT_TODAY("Profit today", Store.Kind.PROFIT, Range.TODAY),
    MINED_TODAY("Mined today", Store.Kind.MINED, Range.TODAY),
    SOLD_TODAY("Items sold today", Store.Kind.SOLD, Range.TODAY),
    PROFIT_WEEK("Profit 7 days", Store.Kind.PROFIT, Range.WEEK),
    SALES_TODAY("Sales today", Store.Kind.SOLD_MONEY, Range.TODAY),
    SALES_WEEK("Sales 7 days", Store.Kind.SOLD_MONEY, Range.WEEK),
    MINED_WEEK("Mined 7 days", Store.Kind.MINED, Range.WEEK),
    SOLD_WEEK("Items sold 7 days", Store.Kind.SOLD, Range.WEEK),
    TP_TODAY("Teleports today", Store.Kind.TP, Range.TODAY),
    TP_WEEK("Teleports 7 days", Store.Kind.TP, Range.WEEK),
    PLAY_TODAY("Playtime today", Store.Kind.PLAY, Range.TODAY);

    public enum Range { NOW, TODAY, WEEK }

    public final String title;
    public final Store.Kind kind;
    public final Range range;

    Metric(String title, Store.Kind kind, Range range) {
        this.title = title;
        this.kind = kind;
        this.range = range;
    }

    public double value(Store s) {
        if (kind == null) return s.lastBalance;
        return switch (range) {
            case TODAY -> s.total(kind, 1);
            case WEEK -> s.total(kind, 7);
            case NOW -> s.lastBalance;
        };
    }

    public String text(Store s) {
        if (kind == null) return s.lastBalance < 0 ? "--" : Fmt.money(s.lastBalance);
        double v = value(s);
        return switch (kind) {
            case PROFIT -> Fmt.signedMoney(v);
            case SOLD_MONEY, EARNED, SPENT -> Fmt.money(v);
            case PLAY -> Fmt.duration((long) v);
            default -> Fmt.compact(v);
        };
    }

    public double[] series(Store s) {
        if (kind == null) return s.balanceSeries(48, 86400);
        return range == Range.WEEK ? s.cumulativeDaily(kind, 7) : s.cumulativeToday(kind);
    }

    public int accent(Store s) {
        if (kind == null) {
            double[] a = series(s);
            return a.length > 1 && a[a.length - 1] < a[0] ? Theme.RED : Theme.GREEN;
        }
        if (kind == Store.Kind.PROFIT) return value(s) < 0 ? Theme.RED : Theme.GREEN;
        if (kind == Store.Kind.SOLD_MONEY) return Theme.GREEN;
        return Theme.SKY;
    }

    public int numberColor(Store s) {
        return kind == Store.Kind.PROFIT ? accent(s) : Theme.TEXT;
    }
}
