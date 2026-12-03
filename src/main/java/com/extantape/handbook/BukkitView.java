package com.extantape.handbook;

import com.extantape.handbook.facts.Facts;
import com.extantape.handbook.visibility.CommandInfo;
import com.extantape.handbook.visibility.Environment;
import com.extantape.handbook.visibility.Viewer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** The live server as the visibility rules see it. Made fresh each time, so nothing goes stale. */
final class BukkitView {
    private BukkitView() {}

    static Viewer viewer(Player player) {
        return new Viewer() {
            @Override
            public boolean has(String permission) {
                return player.hasPermission(permission);
            }

            @Override
            public boolean isSet(String permission) {
                return player.isPermissionSet(permission);
            }

            @Override
            public String world() {
                return player.getWorld().getName();
            }
        };
    }

    /** @param player may be null for the console. */
    static Environment environment(Server server, Facts facts, ServerCommands commands, Player player) {
        Map<String, Object> seen = new HashMap<>();
        return new Environment() {
            @Override
            public boolean pluginEnabled(String name) {
                Plugin plugin = server.getPluginManager().getPlugin(name);
                return plugin != null && plugin.isEnabled();
            }

            @Override
            public boolean commandPresent(String name) {
                return server.getCommandMap().getCommand(name) != null;
            }

            @Override
            public List<CommandInfo> commands() {
                // The console has no list of its own: it isn't a player.
                return player == null ? List.of() : commands.read(server, player);
            }

            @Override
            public Object fact(String name) {
                if (seen.containsKey(name)) return seen.get(name);
                try {
                    Object value = facts.read(name, player);
                    seen.put(name, value);
                    return value;
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException("can't read " + name, e);
                }
            }
        };
    }
}
