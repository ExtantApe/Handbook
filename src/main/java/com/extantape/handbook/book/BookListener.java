package com.extantape.handbook.book;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import com.extantape.handbook.HandbookPlugin;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.persistence.PersistentDataType;

/** Hands out and refreshes the book item on join, respawn and world change. */
public final class BookListener implements Listener {
    /** Join plugins set up inventories and permissions in the first moments, so the book waits a second. */
    private static final long JOIN_DELAY_TICKS = 20;

    private final HandbookPlugin plugin;
    /** Set on a player once they've been handed their first book. */
    private final NamespacedKey givenKey;

    public BookListener(HandbookPlugin plugin) {
        this.plugin = plugin;
        this.givenKey = new NamespacedKey(plugin, "given");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        player.getScheduler().runDelayed(plugin, task -> {
            boolean first = !player.getPersistentDataContainer().has(givenKey, PersistentDataType.BYTE);
            boolean give = first && plugin.config().giveOnFirstJoin() && !player.isDead();
            BookItems.Outcome outcome = plugin.syncBook(player, give);
            if (give && (outcome == BookItems.Outcome.GIVEN || outcome == BookItems.Outcome.CURRENT)) {
                player.getPersistentDataContainer().set(givenKey, PersistentDataType.BYTE, (byte) 1);
            }
        }, null, JOIN_DELAY_TICKS);
    }

    @EventHandler
    public void onRespawn(PlayerPostRespawnEvent event) {
        Player player = event.getPlayer();
        player.getScheduler().run(plugin, task -> plugin.syncBook(player, plugin.config().giveOnRespawn()), null);
    }

    // Config rules can show or hide a page by world, so a book carried into another world is brought up to date.
    // Nothing that depends on a world fact (graves, claims) is in the book at all; see Visibility.
    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        player.getScheduler().run(plugin, task -> plugin.syncBook(player, false), null);
    }

    // A Handbook never lies on the ground, where it would be a second copy for anyone to pick up. This covers one
    // thrown away, one on the cursor or in a work screen when its player leaves, and one falling out of a broken
    // container. Its owner gets another from /help book or at the next respawn.
    @EventHandler(ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent event) {
        if (plugin.books().isHandbook(event.getEntity().getItemStack())) event.setCancelled(true);
    }

    // Before grave plugins collect the drops.
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent event) {
        if (event.getKeepInventory() || !plugin.config().giveOnRespawn()) return;
        plugin.books().removeAtDeath(event.getPlayer(), event.getDrops());
    }
}
