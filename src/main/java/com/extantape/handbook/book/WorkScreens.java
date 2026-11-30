package com.extantape.handbook.book;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.Inventory;

/**
 * Screens that hold a player's items only while they're open. Only their input slots count: a result slot holds no
 * real item yet, and chests and other storage keep their contents when closed.
 */
final class WorkScreens {
    private WorkScreens() {}

    /** By the screen type's name, so this table needs no running server. */
    private static final Map<String, int[]> INPUTS = Map.of(
            "ANVIL", new int[] {0, 1},
            "GRINDSTONE", new int[] {0, 1},
            "SMITHING", new int[] {0, 1, 2},
            "STONECUTTER", new int[] {0},
            "LOOM", new int[] {0, 1, 2},
            "CARTOGRAPHY", new int[] {0, 1},
            "ENCHANTING", new int[] {0, 1},
            "MERCHANT", new int[] {0, 1},
            "BEACON", new int[] {0});

    static List<Integer> inputSlots(Inventory top) {
        if (top instanceof CraftingInventory grid) {
            // The 2x2 grid or a crafting table: slot 0 is the result, and the grid follows it.
            List<Integer> out = new ArrayList<>();
            for (int i = 0; i < grid.getMatrix().length; i++) out.add(i + 1);
            return out;
        }
        return slotsFor(top.getType().name(), top.getSize());
    }

    static List<Integer> slotsFor(String type, int size) {
        List<Integer> out = new ArrayList<>();
        for (int slot : INPUTS.getOrDefault(type, new int[0])) {
            if (slot < size) out.add(slot);
        }
        return out;
    }
}
