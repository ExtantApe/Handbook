package com.extantape.handbook.book;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class WorkScreensTest {
    @Test
    void storageIsNeverAWorkScreen() {
        for (String storage : List.of("CHEST", "ENDER_CHEST", "BARREL", "SHULKER_BOX", "HOPPER", "DISPENSER",
                "DROPPER", "FURNACE", "BREWING", "CRAFTER", "LECTERN")) {
            assertEquals(List.of(), WorkScreens.slotsFor(storage, 54), storage);
        }
    }

    @Test
    void onlyInputSlotsCount() {
        assertEquals(List.of(0, 1), WorkScreens.slotsFor("ANVIL", 3));
        assertEquals(List.of(0), WorkScreens.slotsFor("STONECUTTER", 2));
    }
}
