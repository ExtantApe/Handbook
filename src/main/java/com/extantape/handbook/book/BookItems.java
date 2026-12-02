package com.extantape.handbook.book;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * The Handbook as an item, and finding the ones a player holds. A player keeps one. It never lies on the
 * ground, and it's the third generation of a written book ("tattered"), which the game won't copy.
 */
public final class BookItems {
    public static final String TITLE = "Handbook";
    public static final String AUTHOR = "The server";
    /** The stamp on a book made when there was nothing to put in it. */
    static final String EMPTY = "empty";

    public enum Outcome {
        /** A new book went into the inventory. */
        GIVEN,
        /** The player's book is now up to date. */
        CURRENT,
        /** No book to give: the inventory is full. */
        FULL,
        /** No book, and none was asked for. */
        NONE,
        /** There are no topics to put in a book. */
        NOTHING_TO_SHOW
    }

    /** One place an item can be, with a way to change it. */
    private record Spot(ItemStack item, java.util.function.Consumer<ItemStack> set) {}

    private final NamespacedKey marker;
    private final NamespacedKey stamp;

    public BookItems(Plugin plugin) {
        marker = new NamespacedKey(plugin, "book");
        stamp = new NamespacedKey(plugin, "stamp");
    }

    public boolean isHandbook(ItemStack item) {
        return item != null && item.getType() == Material.WRITTEN_BOOK && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(marker, PersistentDataType.BYTE);
    }

    static String stampOf(List<Component> pages) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            for (Component page : pages) {
                sha.update(GsonComponentSerializer.gson().serialize(page).getBytes(StandardCharsets.UTF_8));
                sha.update((byte) 0);
            }
            return HexFormat.of().formatHex(sha.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private ItemStack make(List<Component> pages, String mark) {
        ItemStack item = new ItemStack(Material.WRITTEN_BOOK);
        item.editMeta(BookMeta.class, meta -> {
            meta.setTitle(TITLE);
            meta.setAuthor(AUTHOR);
            meta.setGeneration(BookMeta.Generation.TATTERED);
            meta.addPages(pages.toArray(Component[]::new));
            meta.getPersistentDataContainer().set(marker, PersistentDataType.BYTE, (byte) 1);
            meta.getPersistentDataContainer().set(stamp, PersistentDataType.STRING, mark);
        });
        return item;
    }

    /**
     * Brings the player's Handbook up to date, in the slot it's in, and removes extra copies.
     *
     * @param pages what the book should say now; empty if there's nothing for this player
     * @param give  also hand over a book if they have none
     */
    public Outcome sync(Player player, List<Component> pages, boolean give) {
        String mark = pages.isEmpty() ? EMPTY : stampOf(pages);
        ItemStack fresh = pages.isEmpty()
                ? make(List.of(Component.text("Your Handbook is being updated.")), EMPTY)
                : make(pages, mark);
        List<Spot> held = held(player);
        if (!held.isEmpty()) {
            Spot keep = held.getFirst();
            ItemStack current = keep.item();
            boolean same = current.getAmount() == 1 && mark.equals(
                    current.getItemMeta().getPersistentDataContainer().get(stamp, PersistentDataType.STRING));
            // An out-of-date book may hold pages this player can't see any more, so it's replaced even when
            // there's nothing new to put in it.
            if (!same) keep.set().accept(fresh);
            for (Spot extra : held.subList(1, held.size())) extra.set().accept(null);
            return pages.isEmpty() ? Outcome.NOTHING_TO_SHOW : Outcome.CURRENT;
        }
        if (!give) return Outcome.NONE;
        if (pages.isEmpty()) return Outcome.NOTHING_TO_SHOW;
        int slot = player.getInventory().firstEmpty();
        if (slot < 0) return Outcome.FULL;
        player.getInventory().setItem(slot, fresh);
        return Outcome.GIVEN;
    }

    /**
     * Every Handbook on the player: inventory, armor and off hand first, then the cursor and the input slots of
     * an open work screen. A chest or other storage isn't theirs, so a copy left in one stays there.
     */
    private List<Spot> held(Player player) {
        List<Spot> out = new ArrayList<>();
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            int slot = i;
            if (isHandbook(inv.getItem(i))) out.add(new Spot(inv.getItem(i), item -> inv.setItem(slot, item)));
        }
        if (isHandbook(player.getItemOnCursor())) {
            out.add(new Spot(player.getItemOnCursor(), player::setItemOnCursor));
        }
        Inventory top = player.getOpenInventory().getTopInventory();
        for (int slot : WorkScreens.inputSlots(top)) {
            if (isHandbook(top.getItem(slot))) out.add(new Spot(top.getItem(slot), item -> top.setItem(slot, item)));
        }
        return out;
    }

    /**
     * Takes the Handbook out of what a dying player drops. They get a new one on respawn, so this stops a second copy
     * ending up on the ground or in a grave. The cursor and open work screens aren't in the drops (the game throws
     * those out itself, and grave plugins collect them), so they're cleared too.
     */
    public void removeAtDeath(Player player, List<ItemStack> drops) {
        drops.removeIf(this::isHandbook);
        if (isHandbook(player.getItemOnCursor())) player.setItemOnCursor(null);
        Inventory top = player.getOpenInventory().getTopInventory();
        for (int slot : WorkScreens.inputSlots(top)) {
            if (isHandbook(top.getItem(slot))) top.setItem(slot, null);
        }
    }
}
