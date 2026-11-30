package com.extantape.handbook.facts;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

/**
 * Reads live facts from other plugins when a page opens, without depending on them. GriefPrevention is read by
 * reflection and LanternGraves through its config. A missing plugin returns null and a changed one throws; either
 * way the section that asked is hidden.
 */
public final class Facts {
    private final PluginManager plugins;

    public Facts(PluginManager plugins) {
        this.plugins = plugins;
    }

    /** @param player may be null (the console), and then facts about a player or their world are unknown. */
    public Object read(String name, Player player) throws ReflectiveOperationException {
        if (name.startsWith("gp.")) return griefPrevention(name, player);
        if (name.equals("lg.graves.here")) return gravesHere(player);
        return null;
    }

    private Object griefPrevention(String name, Player player) throws ReflectiveOperationException {
        Plugin gp = enabled("GriefPrevention");
        if (gp == null) return null;
        Class<?> type = gp.getClass();
        return switch (name) {
            case "gp.tool.claim" -> itemName(field(gp, type, "config_claims_modificationTool"));
            case "gp.tool.inspect" -> itemName(field(gp, type, "config_claims_investigationTool"));
            case "gp.blocks.initial" -> number(field(gp, type, "config_claims_initialBlocks"));
            case "gp.blocks.perhour" -> number(field(gp, type, "config_claims_blocksAccruedPerHour_default"));
            case "gp.blocks.max" -> number(field(gp, type, "config_claims_maxAccruedBlocks_default"));
            case "gp.blocks.remaining" -> {
                if (player == null) yield null;
                Object store = field(gp, type, "dataStore");
                Object data = store.getClass().getMethod("getPlayerData", UUID.class)
                        .invoke(store, player.getUniqueId());
                yield number(data.getClass().getMethod("getRemainingClaimBlocks").invoke(data));
            }
            case "gp.claims.here" -> {
                if (player == null) yield null;
                Object answer = type.getMethod("claimsEnabledForWorld", World.class).invoke(gp, player.getWorld());
                yield answer instanceof Boolean b ? b : null;
            }
            default -> null;
        };
    }

    private Object gravesHere(Player player) {
        Plugin graves = enabled("LanternGraves");
        if (graves == null || player == null || !graves.getConfig().isList("disabled-worlds")) return null;
        List<String> off = graves.getConfig().getStringList("disabled-worlds");
        return !off.contains(player.getWorld().getName());
    }

    private Plugin enabled(String name) {
        Plugin plugin = plugins.getPlugin(name);
        return plugin != null && plugin.isEnabled() ? plugin : null;
    }

    private static Object field(Object owner, Class<?> type, String name) throws ReflectiveOperationException {
        return type.getField(name).get(owner);
    }

    /** "GOLDEN_SHOVEL" as the game's tooltip says it: "golden shovel". */
    static String itemName(Object material) {
        if (!(material instanceof Material m) || m == Material.AIR) return null;
        return m.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    static String number(Object value) {
        if (!(value instanceof Integer i) || i < 0) return null;
        return String.format(Locale.US, "%,d", i);
    }
}
