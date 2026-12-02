package com.extantape.handbook.command;

import com.extantape.handbook.HandbookPlugin;
import com.extantape.handbook.page.Page;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.RemoteConsoleCommandSender;
import org.bukkit.entity.Player;

/**
 * {@code handbook why|who|check|reload} for the console or players with {@code handbook.manage}, and
 * {@code handbook admin} for the server console alone. These print player names and say who can see what.
 */
public final class HandbookCommand {
    public static final String MANAGE = "handbook.manage";

    private final HandbookPlugin plugin;

    public HandbookCommand(HandbookPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * The console may. A player needs {@code handbook.manage} and must not be under the never-admin block, because
     * these name other players, their worlds and groups. Command blocks and anything else are refused, whatever
     * permissions they claim.
     */
    private boolean mayManage(CommandSender sender) {
        if (sender instanceof ConsoleCommandSender || sender instanceof RemoteConsoleCommandSender) return true;
        if (!(sender instanceof Player player)) return false;
        try {
            return Reports.playerMayManage(plugin.loaded().visibility(), plugin.viewer(player), this::adminCheckFailed);
        } catch (RuntimeException e) {
            adminCheckFailed(e);
            return false;
        }
    }

    /**
     * Whether this asker may be told about admin pages. The console may. A player has to pass the admin locks too,
     * whatever {@code handbook.manage} says; if that can't be checked, the answer is no.
     */
    private boolean mayHearAboutAdmin(CommandSender sender) {
        if (!(sender instanceof Player player)) return true;
        try {
            return Reports.playerMayHearAboutAdmin(plugin.loaded().visibility(), plugin.viewer(player),
                    this::adminCheckFailed);
        } catch (RuntimeException e) {
            adminCheckFailed(e);
            return false;
        }
    }

    private void adminCheckFailed(RuntimeException e) {
        plugin.getLogger().log(Level.WARNING, "Couldn't check the admin locks", e);
    }

    public void register(Commands commands) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("handbook")
                .requires(s -> mayManage(s.getSender()))
                .executes(c -> run(c.getSource(), this::usage))
                .then(Commands.literal("why")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests((c, b) -> players(b))
                                .executes(c -> run(c.getSource(), s -> why(s, c.getArgument("player", String.class), null)))
                                .then(Commands.argument("page", StringArgumentType.word())
                                        .executes(c -> run(c.getSource(), s -> why(s,
                                                c.getArgument("player", String.class),
                                                c.getArgument("page", String.class)))))))
                .then(Commands.literal("who")
                        .then(Commands.argument("page", StringArgumentType.word())
                                .executes(c -> run(c.getSource(), s -> who(s, c.getArgument("page", String.class))))))
                .then(Commands.literal("check").executes(c -> run(c.getSource(), this::check)))
                .then(Commands.literal("reload").executes(c -> run(c.getSource(), this::reload)))
                .then(Commands.literal("admin")
                        // The console only: not players, and not remote console, which may be a shared tool.
                        .requires(s -> s.getSender() instanceof ConsoleCommandSender)
                        .executes(c -> run(c.getSource(), this::admin)));
        commands.register(root.build(), "Check and reload the Handbook");
    }

    private interface Action {
        void run(CommandSender sender);
    }

    private int run(CommandSourceStack source, Action action) {
        CommandSender sender = source.getSender();
        if (!mayManage(sender)) {
            sender.sendMessage(Component.text("You can't use that.", NamedTextColor.GOLD));
            return 0;
        }
        try {
            action.run(sender);
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "A handbook command failed", e);
            sender.sendMessage(Component.text("That didn't work. The server log says why.", NamedTextColor.GOLD));
        }
        return 1;
    }

    private static void say(CommandSender sender, List<String> lines) {
        for (String line : lines) {
            sender.sendMessage(line.startsWith("! ")
                    ? Component.text(line, NamedTextColor.GOLD) : Component.text(line));
        }
    }

    private void usage(CommandSender sender) {
        List<String> lines = new java.util.ArrayList<>(List.of("handbook why <player> [page]: what they see, and why",
                "handbook who <page>: who sees a page",
                "handbook check: bad, stale and refused pages",
                "handbook reload: read the files again"));
        if (sender instanceof ConsoleCommandSender) {
            lines.add("handbook admin: the admin pages as text (console only)");
        }
        say(sender, lines);
    }

    private void why(CommandSender sender, String name, String pageId) {
        Player target = plugin.getServer().getPlayerExact(name);
        if (target == null) {
            say(sender, List.of("No player called " + name + " is online."));
            return;
        }
        boolean withAdmin = mayHearAboutAdmin(sender);
        HandbookPlugin.Loaded now = plugin.loaded();
        if (pageId != null && !Reports.known(now.library(), pageId, withAdmin)) {
            say(sender, List.of("No page called " + pageId + "."));
            return;
        }
        List<String> lines = new java.util.ArrayList<>();
        lines.add(target.getName() + " in " + target.getWorld().getName() + ":");
        lines.addAll(Reports.why(now.library(), now.visibility(), plugin.viewer(target),
                plugin.environment(target), pageId, withAdmin));
        say(sender, lines);
    }

    private void who(CommandSender sender, String pageId) {
        boolean withAdmin = mayHearAboutAdmin(sender);
        HandbookPlugin.Loaded now = plugin.loaded();
        if (!Reports.known(now.library(), pageId, withAdmin)) {
            say(sender, List.of("No page called " + pageId + "."));
            return;
        }
        Page page = now.library().get(pageId);
        List<String> names = page == null ? List.of() : plugin.getServer().getOnlinePlayers().stream()
                .filter(p -> now.visibility().decide(page, plugin.viewer(p), plugin.environment(p), false).shown())
                .map(Player::getName).sorted().toList();
        say(sender, List.of(pageId + " is shown to " + (names.isEmpty() ? "nobody online" : String.join(", ", names))
                + "."));
    }

    private void check(CommandSender sender) {
        HandbookPlugin.Loaded now = plugin.loaded();
        say(sender, Reports.check(now.library(), now.config(), plugin.environment(null),
                icon -> Material.matchMaterial(icon) != null, mayHearAboutAdmin(sender)));
    }

    private void reload(CommandSender sender) {
        plugin.reload();
        plugin.logStale();
        HandbookPlugin.Loaded now = plugin.loaded();
        say(sender, List.of(Reports.reloaded(now.library(), now.config(), mayHearAboutAdmin(sender))));
    }

    private void admin(CommandSender sender) {
        if (!(sender instanceof ConsoleCommandSender)) {
            say(sender, List.of("Only the server console can do that."));
            return;
        }
        HandbookPlugin.Loaded now = plugin.loaded();
        say(sender, Reports.adminText(now.library(), now.config(), now.visibility(), plugin.environment(null)));
    }

    private java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> players(
            SuggestionsBuilder builder) {
        plugin.getServer().getOnlinePlayers().stream().map(Player::getName)
                .filter(n -> n.toLowerCase().startsWith(builder.getRemainingLowerCase())).forEach(builder::suggest);
        return builder.buildFuture();
    }
}
