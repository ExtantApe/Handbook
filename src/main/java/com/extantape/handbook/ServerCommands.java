package com.extantape.handbook;

import com.extantape.handbook.visibility.CommandInfo;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.Server;
import org.bukkit.command.Command;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.PluginIdentifiableCommand;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissibleBase;
import org.bukkit.permissions.ServerOperator;
import org.bukkit.plugin.Plugin;

/**
 * Reads the server's commands for the More commands list. Only commands that a plugin added are read. Whether every player may use a command is asked of a
 * stand-in player who holds only the default permissions and isn't an operator. If a check can't be made for a
 * command, the answer is no, so a command only shows when the server plainly lets everyone use it.
 */
final class ServerCommands {
    private volatile CommandDispatcher<CommandSourceStack> dispatcher;

    /** Kept from the commands event, so plugin commands can be asked with their own rules. */
    void dispatcher(CommandDispatcher<CommandSourceStack> dispatcher) {
        this.dispatcher = dispatcher;
    }

    List<CommandInfo> read(Server server, Player viewer) {
        Map<String, Command> known = server.getCommandMap().getKnownCommands();
        // A command is known under its name, each alias and plugin:name. Gather its plain labels once.
        Map<Command, List<String>> labels = new IdentityHashMap<>();
        Map<Command, String> fromPlugin = new IdentityHashMap<>();
        Set<String> plugins = new HashSet<>();
        for (Plugin plugin : server.getPluginManager().getPlugins()) {
            if (plugin.isEnabled()) plugins.add(plugin.getName().toLowerCase(Locale.ROOT));
        }
        // Paper's map doesn't hand out its commands through forEach, so each name is looked up on its own.
        for (String key : List.copyOf(known.keySet())) {
            if (key.indexOf(':') >= 0) continue;
            Command command = known.get(key);
            if (command == null) continue;
            String plugin = pluginOf(command, key, known, plugins);
            if (plugin == null) continue;
            labels.computeIfAbsent(command, c -> new ArrayList<>()).add(key);
            fromPlugin.put(command, plugin);
        }
        DefaultPlayer everyone = new DefaultPlayer();
        try {
            List<CommandInfo> out = new ArrayList<>();
            labels.forEach((command, keys) -> {
                String name = command.getName();
                if (!keys.contains(name)) name = keys.getFirst();
                boolean viewerMay = command.testPermissionSilent(viewer);
                boolean everyPlayerMay = viewerMay && everyone.may(command, name, dispatcher, viewer);
                List<String> all = new ArrayList<>(keys);
                all.addAll(command.getAliases());
                out.add(new CommandInfo(fromPlugin.get(command), name, all, command.getDescription(), viewerMay, everyPlayerMay));
            });
            return out;
        } finally {
            everyone.close();
        }
    }

    /**
     * The plugin that added a command, or null for the game's own and the server's (minecraft:, bukkit:, paper:),
     * which have no description to show and some of which are for admins. The same command can be held under its
     * plain label and plugin:label as two objects, so the label is matched, never the object.
     */
    private static String pluginOf(Command command, String label, Map<String, Command> known, Set<String> plugins) {
        if (command instanceof PluginIdentifiableCommand owned) {
            Plugin plugin = owned.getPlugin();
            return plugin != null && plugin.isEnabled() ? plugin.getName().toLowerCase(Locale.ROOT) : null;
        }
        for (String plugin : plugins) {
            if (known.containsKey(plugin + ":" + label)) return plugin;
        }
        return null;
    }

    /** A player with only the default permissions. */
    private static final class DefaultPlayer {
        private final PermissibleBase base = new PermissibleBase(new ServerOperator() {
            @Override
            public boolean isOp() {
                return false;
            }

            @Override
            public void setOp(boolean value) {
                throw new UnsupportedOperationException();
            }
        });
        private final Player player = (Player) Proxy.newProxyInstance(ServerCommands.class.getClassLoader(),
                new Class<?>[] {Player.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "hasPermission" -> args[0] instanceof Permission p ? base.hasPermission(p)
                            : base.hasPermission((String) args[0]);
                    case "isPermissionSet" -> args[0] instanceof Permission p ? base.isPermissionSet(p)
                            : base.isPermissionSet((String) args[0]);
                    case "isOp" -> false;
                    case "getName" -> "Handbook check";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    case "toString" -> "Handbook default player check";
                    // Anything else would need a real player, so the check that asked for it fails and counts as no.
                    default -> throw new UnsupportedOperationException(method.getName());
                });

        /** True only when a check plainly says yes. */
        boolean may(Command command, String name, CommandDispatcher<CommandSourceStack> dispatcher, Player viewer) {
            // A plugin.yml command answers to its permission. Its Brigadier node would let anyone in when it has none.
            if (dispatcher != null && !(command instanceof PluginCommand)) {
                CommandNode<CommandSourceStack> node = dispatcher.getRoot().getChild(name);
                if (node != null) {
                    // An alias that points at another command. The command itself is listed under its own name.
                    if (node.getRedirect() != null) return false;
                    try {
                        return node.canUse(source(viewer));
                    } catch (RuntimeException | LinkageError e) {
                        // A node that needs a real player. Fall through to the command's permission.
                    }
                }
            }
            try {
                String permission = command.getPermission();
                if (permission == null || permission.isBlank()) return false;
                return command.testPermissionSilent(player);
            } catch (RuntimeException | LinkageError e) {
                return false;
            }
        }

        private CommandSourceStack source(Player viewer) {
            return (CommandSourceStack) Proxy.newProxyInstance(ServerCommands.class.getClassLoader(),
                    new Class<?>[] {CommandSourceStack.class}, (proxy, method, args) -> switch (method.getName()) {
                        case "getSender" -> player;
                        case "getExecutor" -> player;
                        case "getLocation" -> viewer.getLocation();
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "equals" -> proxy == args[0];
                        case "toString" -> "Handbook default player check";
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }

        void close() {
            base.clearPermissions();
        }
    }
}
