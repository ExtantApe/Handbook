package com.extantape.handbook.command;

import com.extantape.handbook.HandbookPlugin;
import com.extantape.handbook.book.BookItems;
import com.extantape.handbook.book.ItemSource;
import com.extantape.handbook.render.BookRenderer;
import com.extantape.handbook.render.MenuRenderer;
import com.extantape.handbook.render.Topic;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /help}, replacing Paper's own for players. The console and anything else that isn't a player still gets
 * Paper's.
 */
public final class HelpCommand {
    private final HandbookPlugin plugin;

    public HelpCommand(HandbookPlugin plugin) {
        this.plugin = plugin;
    }

    public void register(Commands commands) {
        commands.register(Commands.literal("help")
                .executes(c -> run(c.getSource(), null))
                .then(Commands.argument("topic", StringArgumentType.greedyString())
                        .suggests((c, builder) -> suggest(c.getSource(), builder))
                        .executes(c -> run(c.getSource(), StringArgumentType.getString(c, "topic"))))
                .build(), "Open the Handbook");
    }

    private int run(CommandSourceStack source, String argument) {
        CommandSender sender = source.getSender();
        if (!(sender instanceof Player player)) {
            plugin.getServer().dispatchCommand(sender, argument == null ? "bukkit:help" : "bukkit:help " + argument);
            return 1;
        }
        try {
            handle(player, argument == null ? null : argument.strip().toLowerCase(Locale.ROOT));
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "/help failed", e);
            player.sendMessage(Component.text("The Handbook couldn't open. Please tell an admin.", NamedTextColor.GOLD));
        }
        return 1;
    }

    private void handle(Player player, String argument) {
        if ("book".equals(argument)) {
            giveBook(player);
            return;
        }
        ItemSource.Contents contents = visible(player);
        List<Topic> topics = contents.topics();
        if (argument == null || argument.isEmpty()) {
            MenuRenderer.menu(topics).forEach(player::sendMessage);
        } else if (argument.equals("all")) {
            if (topics.isEmpty()) {
                MenuRenderer.menu(topics).forEach(player::sendMessage);
            } else {
                open(player, BookRenderer.full(contents.intro(), contents.footer(), topics));
            }
        } else {
            Topic topic = topics.stream().filter(t -> t.id().equals(argument)).findFirst().orElse(null);
            if (topic == null) {
                // The same words for a page that's hidden and one that doesn't exist.
                player.sendMessage(Component.text("No topic called that. Type /help to see your topics.",
                        NamedTextColor.GOLD));
            } else {
                open(player, BookRenderer.single(topic));
            }
        }
    }

    /** Everything this player may see on screen right now, admin pages included if they pass the locks. */
    private ItemSource.Contents visible(Player player) {
        HandbookPlugin.Loaded now = plugin.loaded();
        return ItemSource.Collect.contents(now.library().pages(), now.visibility(), plugin.viewer(player),
                plugin.environment(player), false);
    }

    private static void open(Player player, List<Component> pages) {
        player.openBook(Book.book(Component.text(BookItems.TITLE), Component.text(BookItems.AUTHOR), pages));
    }

    private void giveBook(Player player) {
        Component message = switch (plugin.syncBook(player, true)) {
            case GIVEN -> Component.text("Here's your Handbook.", NamedTextColor.GREEN);
            case CURRENT -> Component.text("You already have your Handbook. It's up to date.", NamedTextColor.GREEN);
            case FULL -> Component.text("Your inventory is full. Make a space, then type /help book again.",
                    NamedTextColor.GOLD);
            case NOTHING_TO_SHOW, NONE -> Component.text("There's nothing to put in a Handbook here right now.",
                    NamedTextColor.GOLD);
        };
        player.sendMessage(message);
    }

    private CompletableFuture<Suggestions> suggest(CommandSourceStack source, SuggestionsBuilder builder) {
        if (source.getSender() instanceof Player player) {
            String typed = builder.getRemainingLowerCase();
            try {
                // Only what this player can see, so suggestions give nothing away.
                java.util.stream.Stream.concat(visible(player).topics().stream().map(Topic::id),
                                java.util.stream.Stream.of("all", "book"))
                        .filter(id -> id.startsWith(typed)).forEach(builder::suggest);
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "/help suggestions failed", e);
            }
        }
        return builder.buildFuture();
    }
}
