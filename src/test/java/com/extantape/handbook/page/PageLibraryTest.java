package com.extantape.handbook.page;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extantape.handbook.Fakes;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PageLibraryTest {
    @TempDir
    Path folder;

    @Test
    void everyBuiltInPageLoads() {
        PageLibrary library = PageLibrary.load(folder.resolve("none"));
        assertEquals(PageLibrary.BUILT_IN.size(), library.pages().size(), library.problems().toString());
        assertTrue(library.problems().isEmpty());
        assertTrue(library.get("admin-check").admin());
        assertEquals(1, library.pages().stream().filter(Page::admin).count());
    }

    @Test
    void aServerPageReplacesABuiltInOne() {
        PageLibrary library = Fakes.library(folder, Map.of("claims.yml", Fakes.page("claims", "player", "")));
        assertEquals("Example claims", library.get("claims").title());
        assertEquals("server", library.get("claims").layer());
    }

    @Test
    void anAdminPageCannotBeMadeAPlayerPage() {
        PageLibrary library = Fakes.library(folder,
                Map.of("admin-check.yml", Fakes.page("admin-check", "player", "")));
        assertNull(library.get("admin-check"), "neither version may show");
        assertTrue(library.hidden().get("admin-check").startsWith("refused"));
    }

    @Test
    void aServerCanReplaceAnAdminPageWithItsOwnAdminPage() {
        PageLibrary library = Fakes.library(folder,
                Map.of("admin-check.yml", Fakes.page("admin-check", "admin", "")));
        assertTrue(library.get("admin-check").admin());
    }

    @Test
    void aBadFileHidesOnlyItsOwnPageIncludingTheBuiltInItWouldReplace() {
        PageLibrary library = Fakes.library(folder, Map.of(
                "claims.yml", "id: claims\n  tier: [",
                "example-good.yml", Fakes.page("example-good", "player", "")));
        assertNull(library.get("claims"));
        assertNotNull(library.get("example-good"));
        assertNotNull(library.get("graves"));
        assertEquals(1, library.problems().size());
    }

    @Test
    void aFileNamedForAnotherIdHidesBoth() {
        PageLibrary library = Fakes.library(folder, Map.of("graves.yml", Fakes.page("circles", "player", "")));
        assertNull(library.get("graves"));
        assertNull(library.get("circles"));
    }

    @Test
    void twoFilesForOneIdHideIt() {
        PageLibrary library = Fakes.library(folder, Map.of(
                "example.yml", Fakes.page("example", "player", ""),
                "example.yaml", Fakes.page("example", "player", "")));
        assertNull(library.get("example"));
    }

    @Test
    void mistakesAreRefusedNotGuessed() {
        String good = Fakes.page("example", "player", "");
        for (String bad : new String[] {
                good.replace("tier: player", "tier: Player"),
                good.replace("tier: player\n", ""),
                good + "permisson: example.node\n",
                good.replace("order: 500", "order: soon"),
                good.replace("sections:", "permission: \"\"\nsections:"),
                good + "tier: admin\n",
                Fakes.page("book", "player", ""),
                "!!java.io.File [\"x\"]",
                "x".repeat(70_000)}) {
            PageLibrary library = Fakes.library(folder, Map.of(
                    (bad.contains("id: book") ? "book.yml" : "example.yml"), bad));
            assertNull(library.get("example"), bad.substring(0, Math.min(80, bad.length())));
            assertNull(library.get("book"));
        }
    }

    @Test
    void otherFilesAreIgnoredAndReported() {
        PageLibrary library = Fakes.library(folder, Map.of("claims.yml.bak", "whatever", ".hidden.yml", "[["));
        assertNotNull(library.get("claims"));
        assertEquals(1, library.problems().size());
        assertFalse(library.hidden().containsKey("claims"));
    }
}
