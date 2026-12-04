package dev.donutstats;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;

/**
 * config/donutstats.json
 * The three regex patterns below decide how chat messages are understood.
 * They are best guesses: turn on "debugChat", play a bit, then look at
 * config/donutstats-chat.log and adjust the patterns to the server's real messages.
 */
public final class Cfg {
    public static final class Pos {
        public boolean on;
        public int x, y;
        public Pos() {}
        Pos(boolean on, int x, int y) { this.on = on; this.x = x; this.y = y; }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("donutstats.json"); }

    public boolean hudVisible = true;
    public float scale = 1.0f;
    public int opacity = 72;
    public boolean debugChat = false;
    public boolean balanceFromChat = false;

    /** group 1 = balance, e.g. "Money: $1.5M" */
    public String balancePattern = "(?i)(?:money|balance|bal)\\D{0,6}\\$?\\s*([0-9][0-9.,]*[kKmMbBtT]?)";
    /** group 1 = quantity (optional), group 2 = item, group 3 = money */
    public String sellPattern = "(?i)sold\\s+(?:(\\d+)\\s*x?\\s+)?(.+?)\\s+for\\s+\\$?([0-9][0-9.,]*[kKmMbBtT]?)";
    /** a message that means "the teleport actually happened" */
    public String tpSuccessPattern = "(?i)(teleport(?:ing|ed)?\\s+to|accepted your teleport request|teleport request accepted)";
    /** commands whose first argument is a player name */
    public List<String> tpCommands = new ArrayList<>(List.of("tpa", "tpahere", "tpask", "tpaccept"));

    public Map<String, Pos> hud = new LinkedHashMap<>();

    private transient Pattern pBal, pSell, pTp;

    public Pos pos(Metric m) {
        return hud.computeIfAbsent(m.name(), k -> {
            int i = m.ordinal();
            boolean on = m == Metric.BALANCE || m == Metric.PROFIT_TODAY || m == Metric.MINED_TODAY || m == Metric.SOLD_TODAY;
            return new Pos(on, 6 + (i / 6) * 102, 6 + (i % 6) * 42);
        });
    }

    public Pattern bal() { return pBal != null ? pBal : (pBal = compile(balancePattern)); }
    public Pattern sell() { return pSell != null ? pSell : (pSell = compile(sellPattern)); }
    public Pattern tp() { return pTp != null ? pTp : (pTp = compile(tpSuccessPattern)); }

    private static Pattern compile(String p) {
        try { return Pattern.compile(p); }
        catch (Exception e) { return Pattern.compile("(?!)"); }
    }

    public static Cfg load() {
        try {
            if (Files.exists(path())) {
                Cfg c = GSON.fromJson(Files.readString(path()), Cfg.class);
                if (c != null) {
                    if (c.hud == null) c.hud = new LinkedHashMap<>();
                    if (c.tpCommands == null) c.tpCommands = new ArrayList<>();
                    return c;
                }
            }
        } catch (Exception e) {
            DonutStatsMod.LOG.warn("Could not read config", e);
        }
        Cfg c = new Cfg();
        c.save();
        return c;
    }

    public void save() {
        try {
            Files.createDirectories(path().getParent());
            Files.writeString(path(), GSON.toJson(this));
        } catch (Exception e) {
            DonutStatsMod.LOG.warn("Could not save config", e);
        }
    }
}
