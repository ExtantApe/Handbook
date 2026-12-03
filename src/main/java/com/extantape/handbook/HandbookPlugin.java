package com.extantape.handbook;

import com.extantape.handbook.book.BookItems;
import com.extantape.handbook.book.BookListener;
import com.extantape.handbook.book.ItemSource;
import com.extantape.handbook.command.HandbookCommand;
import com.extantape.handbook.command.HelpCommand;
import com.extantape.handbook.config.HandbookConfig;
import com.extantape.handbook.facts.Facts;
import com.extantape.handbook.page.PageLibrary;
import com.extantape.handbook.render.BookRenderer;
import com.extantape.handbook.visibility.Environment;
import com.extantape.handbook.visibility.Viewer;
import com.extantape.handbook.visibility.Visibility;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** Handbook: a {@code /help} menu and a book that show each player what they can do. */
public final class HandbookPlugin extends JavaPlugin {
    /** Everything read from disk, swapped in one piece on reload. */
    public record Loaded(PageLibrary library, HandbookConfig config, Visibility visibility) {}

    private final Set<String> logged = ConcurrentHashMap.newKeySet();
    private Loaded loaded;
    private Facts facts;
    private BookItems books;
    private final ServerCommands commands = new ServerCommands();

    @Override
    public void onEnable() {
        try {
            // Only on a first start. If the file goes missing later, that counts as a broken config.
            if (HandbookConfig.isFirstStart(getDataFolder().toPath())) saveResource("config.yml", false);
        } catch (IllegalArgumentException e) {
            getLogger().log(Level.SEVERE, "Couldn't write the default config.yml", e);
        }
        facts = new Facts(getServer().getPluginManager());
        books = new BookItems(this);
        reload();
        getServer().getPluginManager().registerEvents(new BookListener(this), this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            commands.dispatcher(event.registrar().getDispatcher());
            new HelpCommand(this).register(event.registrar());
            new HandbookCommand(this).register(event.registrar());
        });
        // Other plugins are still starting, so stale pages are looked for on the first tick.
        getServer().getGlobalRegionScheduler().run(this, task -> logStale());
    }

    /** Reads pages and config again. */
    public void reload() {
        logged.clear();
        PageLibrary library = PageLibrary.load(getDataFolder().toPath().resolve("pages"));
        HandbookConfig config = HandbookConfig.load(getDataFolder().toPath().resolve("config.yml"));
        loaded = new Loaded(library, config, new Visibility(config, this::checkFailed));
        library.problems().forEach(p -> getLogger().warning(p));
        config.problems().forEach(p -> getLogger().warning(p));
        library.pages().forEach(page -> {
            String refused = config.broken() == null ? Visibility.refusal(page, config) : null;
            if (refused != null) getLogger().warning(page.id() + " is hidden: " + refused);
        });
    }

    /** Logs each page whose plugin or command isn't there. */
    public void logStale() {
        Environment env = environment(null);
        loaded.library().pages().forEach(page -> {
            String missing = Visibility.missing(page.needs(), env);
            if (missing != null) getLogger().info(page.id() + " is hidden: " + missing);
        });
    }

    /** A check threw, so something got hidden. Said once for each thing, until the next reload. */
    private void checkFailed(String key, Throwable error) {
        if (logged.add(key + " " + error.getClass().getName())) {
            getLogger().log(Level.WARNING, "A check for " + key + " failed, so it's hidden", error);
        }
    }

    public Loaded loaded() {
        return loaded;
    }

    public HandbookConfig config() {
        return loaded.config();
    }

    public BookItems books() {
        return books;
    }

    public Viewer viewer(Player player) {
        return BukkitView.viewer(player);
    }

    /** @param player may be null for the console. */
    public Environment environment(Player player) {
        return BukkitView.environment(getServer(), facts, commands, player);
    }

    /** The pages of the book item for this player. Empty if there are no topics for them. */
    public List<Component> itemPages(Player player) {
        Loaded now = loaded;
        ItemSource.Contents contents = ItemSource.of(now.library(), now.visibility(), viewer(player),
                environment(player));
        if (contents.topics().isEmpty()) return List.of();
        return BookRenderer.full(contents.intro(), contents.footer(), contents.topics());
    }

    public BookItems.Outcome syncBook(Player player, boolean give) {
        List<Component> pages;
        try {
            pages = itemPages(player);
        } catch (RuntimeException e) {
            // With no way to tell what belongs in it, an old book is blanked rather than left as it was.
            checkFailed("the book item", e);
            pages = List.of();
        }
        return books.sync(player, pages, give);
    }
}
