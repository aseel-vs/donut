package dev.donutstats;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.client.player.v1.ClientPlayerBlockBreakEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.regex.Matcher;

public final class DonutStatsMod implements ClientModInitializer {
    public static final String ID = "donutstats";
    public static final Logger LOG = LoggerFactory.getLogger(ID);

    public static Store store;
    public static Cfg cfg;

    private static KeyMapping openKey, hudKey;
    private String pendingTp;
    private long pendingTpAt;
    private int ticks;

    @Override
    public void onInitializeClient() {
        cfg = Cfg.load();
        store = Store.load();

        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "main"));
        openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.donutstats.open", InputConstants.Type.KEYSYM, InputConstants.KEY_COMMA, cat));
        hudKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.donutstats.hud", InputConstants.Type.KEYSYM, InputConstants.KEY_J, cat));

        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(ID, "hud"), Hud::extract);

        ClientTickEvents.END_CLIENT_TICK.register(this::onTick);

        // blocks mined (counted when the client breaks a block)
        ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) ->
                store.mined(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath()));

        // chat -> sales, teleports, (optional) balance
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) onChat(message.getString());
        });

        // remember who the last /tpa style command targeted
        ClientSendMessageEvents.COMMAND.register(command -> {
            String[] p = command.trim().split("\\s+");
            if (p.length >= 2 && cfg.tpCommands.contains(p[0].toLowerCase())) {
                pendingTp = p[1];
                pendingTpAt = System.currentTimeMillis();
            }
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> {
            store.save();
            cfg.save();
        });
    }

    private void onTick(Minecraft mc) {
        while (openKey.consumeClick()) {
            if (mc.screen == null) mc.setScreen(new StatsScreen());
        }
        while (hudKey.consumeClick()) {
            cfg.hudVisible = !cfg.hudVisible;
            cfg.save();
        }
        if (mc.player == null || mc.level == null) return;

        ticks++;
        if (ticks % 20 == 0) store.play(1);
        if (ticks % 40 == 0) pollScoreboard(mc);
        if (ticks % 6000 == 0) store.save();
    }

    private void onChat(String s) {
        if (cfg.debugChat && s.matches("(?is).*(sold|sell|teleport|tpa|\\$|balance|money).*")) {
            try {
                Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("donutstats-chat.log"),
                        s.replace('\n', ' ') + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (Exception ignored) { }
        }

        Matcher m = cfg.sell().matcher(s);
        if (m.find() && m.groupCount() >= 3) {
            long qty = m.group(1) == null ? 1 : Math.max(1, (long) Fmt.parse(m.group(1)));
            store.sold(m.group(2).trim().toLowerCase().replace(' ', '_'), qty, Fmt.parse(m.group(3)));
            return;
        }

        if (cfg.tp().matcher(s).find()) {
            boolean fresh = pendingTp != null && System.currentTimeMillis() - pendingTpAt < 90_000;
            store.teleport(fresh ? pendingTp : null);
            pendingTp = null;
            return;
        }

        if (cfg.balanceFromChat) {
            Matcher b = cfg.bal().matcher(s);
            if (b.find()) store.balance(Fmt.parse(b.group(1)));
        }
    }

    /** Reads the sidebar scoreboard and looks for a "Money ..." style line. */
    private void pollScoreboard(Minecraft mc) {
        try {
            Scoreboard sb = mc.level.getScoreboard();
            Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
            if (obj == null) return;
            for (PlayerScoreEntry e : sb.listPlayerScores(obj)) {
                PlayerTeam team = sb.getPlayersTeam(e.owner());
                String line = PlayerTeam.formatNameForTeam(team, Component.literal(e.owner())).getString();
                if (e.display() != null) line += e.display().getString();
                Matcher m = cfg.bal().matcher(line);
                if (m.find()) {
                    store.balance(Fmt.parse(m.group(1)));
                    return;
                }
            }
        } catch (Exception ex) {
            LOG.debug("Scoreboard read failed", ex);
        }
    }
}
