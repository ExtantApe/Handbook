package com.extantape.handbooktest;

import com.mojang.brigadier.arguments.StringArgumentType;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissibleBase;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.permissions.PermissionAttachmentInfo;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/** For throwaway test servers only: looks inside inventories and breaks one permission check on purpose. */
public final class TestHelper extends JavaPlugin {
    private final Map<String, PermissibleBase> originals = new HashMap<>();
    private final Map<String, org.bukkit.inventory.Inventory> chests = new HashMap<>();

    @Override
    public void onEnable() {
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> event.registrar().register(
                Commands.literal("hbtest")
                        .requires(s -> s.getSender() instanceof ConsoleCommandSender)
                        .then(Commands.argument("args", StringArgumentType.greedyString()).executes(c -> {
                            run(c.getSource().getSender(), StringArgumentType.getString(c, "args").split(" "));
                            return 1;
                        })).build()));
    }

    private void say(String line) {
        getLogger().info("hbtest " + line);
    }

    private void run(CommandSender sender, String[] a) {
        try {
            if (a[0].equals("ground")) {
                for (var world : Bukkit.getWorlds()) {
                    for (Item item : world.getEntitiesByClass(Item.class)) say("ground " + describe(item.getItemStack()));
                }
                say("done");
                return;
            }
            Player player = Bukkit.getPlayerExact(a[1]);
            switch (a[0]) {
                case "break" -> swap(player, a[2]);
                case "fix" -> restore(player);
                case "inv" -> {
                    for (int i = 0; i < player.getInventory().getSize(); i++) {
                        ItemStack item = player.getInventory().getItem(i);
                        if (item != null) say("slot " + i + " " + describe(item));
                    }
                    if (!player.getItemOnCursor().isEmpty()) say("cursor " + describe(player.getItemOnCursor()));
                    var top = player.getOpenInventory().getTopInventory();
                    for (int i = 0; i < top.getSize(); i++) {
                        ItemStack item = top.getItem(i);
                        if (item != null && !item.isEmpty()) say("grid " + i + " " + describe(item));
                    }
                }
                // Moves whatever is in one inventory slot to another place, as a player dragging it would.
                case "move" -> {
                    ItemStack item = player.getInventory().getItem(Integer.parseInt(a[2]));
                    player.getInventory().setItem(Integer.parseInt(a[2]), null);
                    if (a[3].equals("cursor")) player.setItemOnCursor(item);
                    else if (a[3].equals("grid")) player.getOpenInventory().getTopInventory().setItem(1, item);
                    else player.getInventory().setItem(Integer.parseInt(a[3]), item);
                }
                case "duplicate" -> player.getInventory().setItem(Integer.parseInt(a[3]),
                        player.getInventory().getItem(Integer.parseInt(a[2])).clone());
                // Asks the game's own crafting rules to copy the book in a slot, then does the same with an
                // original to show the check can tell the difference.
                case "copy" -> {
                    ItemStack book = player.getInventory().getItem(Integer.parseInt(a[2])).clone();
                    say("copy handbook " + craft(player, book));
                    ItemStack control = book.clone();
                    control.editMeta(BookMeta.class, m -> m.setGeneration(BookMeta.Generation.ORIGINAL));
                    say("copy control " + craft(player, control));
                }
                // Opens a made-up chest holding a copy of the book in a slot, or says what the open one holds.
                case "chest" -> {
                    var chest = Bukkit.createInventory(null, 27);
                    chest.setItem(0, player.getInventory().getItem(Integer.parseInt(a[2])).clone());
                    chests.put(player.getName(), chest);
                    player.openInventory(chest);
                }
                case "chestinv" -> {
                    for (ItemStack item : chests.get(player.getName()).getContents()) {
                        if (item != null && !item.isEmpty()) say("chest " + item.getType().name() + " x" + item.getAmount());
                    }
                }
                case "table" -> player.openWorkbench(null, true);
                case "anvil" -> player.openAnvil(null, true);
                case "top" -> player.getOpenInventory().getTopInventory()
                        .setItem(Integer.parseInt(a[3]), take(player, Integer.parseInt(a[2])));
                // Throws the item in a slot on the ground, as pressing the drop key does.
                case "drop" -> player.dropItem(Integer.parseInt(a[2]), Integer.MAX_VALUE);
                case "clear" -> player.getInventory().clear();
                case "fill" -> {
                    for (int i = 0; i < 36; i++) {
                        if (player.getInventory().getItem(i) == null) player.getInventory().setItem(i, new ItemStack(Material.COBBLESTONE));
                    }
                }
                default -> say("unknown");
            }
            say("done");
        } catch (Exception e) {
            say("failed " + e);
        }
    }

    private static ItemStack take(Player player, int slot) {
        ItemStack item = player.getInventory().getItem(slot);
        player.getInventory().setItem(slot, null);
        return item;
    }

    private String craft(Player player, ItemStack book) {
        ItemStack[] grid = new ItemStack[9];
        for (int i = 0; i < 9; i++) grid[i] = new ItemStack(Material.AIR);
        grid[0] = book;
        grid[1] = new ItemStack(Material.WRITABLE_BOOK);
        ItemStack result = Bukkit.craftItem(grid, player.getWorld(), player);
        return result.getType().name();
    }

    private static String describe(ItemStack item) {
        String out = item.getType().name() + " x" + item.getAmount();
        if (item.getType() == Material.WRITTEN_BOOK && item.getItemMeta() instanceof BookMeta meta) {
            var data = meta.getPersistentDataContainer();
            StringBuilder pages = new StringBuilder("[");
            for (int i = 0; i < meta.pages().size(); i++) {
                if (i > 0) pages.append(',');
                pages.append(GsonComponentSerializer.gson().serialize(meta.pages().get(i)));
            }
            out += " book {\"title\":\"" + meta.getTitle() + "\",\"author\":\"" + meta.getAuthor()
                    + "\",\"generation\":\"" + meta.getGeneration() + "\",\"keys\":\"" + data.getKeys()
                    + "\",\"pages\":" + pages + "]}";
        }
        return out;
    }

    private static Field permissible(Player player) throws NoSuchFieldException {
        for (Class<?> type = player.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField("perm");
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                // Keep looking up the class tree.
            }
        }
        throw new NoSuchFieldException("perm");
    }

    private void swap(Player player, String node) throws ReflectiveOperationException {
        Field field = permissible(player);
        PermissibleBase old = (PermissibleBase) field.get(player);
        originals.put(player.getName(), old);
        field.set(player, new Broken(player, old, node));
    }

    private void restore(Player player) throws ReflectiveOperationException {
        PermissibleBase old = originals.remove(player.getName());
        if (old != null) permissible(player).set(player, old);
    }

    /** Answers like the real one, except that asking about one permission throws. */
    private static final class Broken extends PermissibleBase {
        private final PermissibleBase real;
        private final String node;

        Broken(Player player, PermissibleBase real, String node) {
            super(player);
            this.real = real;
            this.node = node;
        }

        private void check(String name) {
            if (name.equalsIgnoreCase(node)) throw new IllegalStateException("broken on purpose: " + node);
        }

        @Override
        public boolean isOp() {
            return real.isOp();
        }

        @Override
        public boolean isPermissionSet(String name) {
            check(name);
            return real.isPermissionSet(name);
        }

        @Override
        public boolean isPermissionSet(Permission permission) {
            check(permission.getName());
            return real.isPermissionSet(permission);
        }

        @Override
        public boolean hasPermission(String name) {
            check(name);
            return real.hasPermission(name);
        }

        @Override
        public boolean hasPermission(Permission permission) {
            check(permission.getName());
            return real.hasPermission(permission);
        }

        @Override
        public PermissionAttachment addAttachment(Plugin plugin) {
            return real.addAttachment(plugin);
        }

        @Override
        public void recalculatePermissions() {
            if (real != null) real.recalculatePermissions();
        }

        @Override
        public java.util.Set<PermissionAttachmentInfo> getEffectivePermissions() {
            return real.getEffectivePermissions();
        }
    }
}
