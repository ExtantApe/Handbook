package com.extantape.handbook.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HandbookConfigTest {
    @TempDir
    Path folder;

    @Test
    void theShippedConfigReadsCleanly() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/config.yml")) {
            HandbookConfig config = HandbookConfig.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            assertNull(config.broken());
            assertNull(config.adminBroken());
            assertTrue(config.problems().isEmpty(), config.problems().toString());
            assertTrue(config.rules().isEmpty());
            assertTrue(config.giveOnFirstJoin());
            assertTrue(config.giveOnRespawn());
        }
    }

    @Test
    void aMissingFileCountsAsBroken() {
        HandbookConfig config = HandbookConfig.load(folder.resolve("config.yml"));
        assertNotNull(config.broken());
        assertFalse(config.giveOnFirstJoin());
        assertFalse(config.giveOnRespawn());
    }

    @Test
    void aMissingFileSaysItIsMissing() {
        assertTrue(HandbookConfig.load(folder.resolve("config.yml")).broken().contains("missing"));
    }

    /** Review finding: a deleted config.yml was quietly rewritten, dropping never-admin groups after a restart. */
    @Test
    void defaultsAreWrittenOnlyOnATrueFirstStart() throws IOException {
        Path data = folder.resolve("Handbook");
        assertTrue(HandbookConfig.isFirstStart(data), "no folder yet: a first start");
        Files.createDirectories(data);
        assertFalse(HandbookConfig.isFirstStart(data), "the folder is there but config.yml was deleted");
        Files.writeString(data.resolve("config.yml"), "pages: {}\n");
        assertFalse(HandbookConfig.isFirstStart(data));
    }

    @Test
    void anUnreadableBookSwitchStaysOff() {
        HandbookConfig config = HandbookConfig.parse("book:\n  give-on-respawn: sometimes");
        assertFalse(config.giveOnFirstJoin());
        assertFalse(config.giveOnRespawn());
    }
}
