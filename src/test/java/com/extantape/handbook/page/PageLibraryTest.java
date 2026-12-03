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

    /**
     * Review finding: built-in pages promised things the plugins' code doesn't back (graves only the owner can open,
     * chat only a circle hears). These phrases must not come back.
     */
    @Test
    void builtInPagesMakeNoPromiseThePluginsDontKeep() {
        PageLibrary library = PageLibrary.load(folder.resolve("none"));
        String all = String.join("\n", library.pages().stream()
                .flatMap(p -> p.sections().stream()).flatMap(s -> s.lines().stream()).toList()).toLowerCase();
        for (String promise : java.util.List.of("only you can open", "never go away", "nobody else",
                "your chat goes", "can hear you", "get everything back", "comes back when you respawn",
                "stay safe", "the land around it is now yours", "stays on the ground")) {
            assertFalse(all.contains(promise), promise);
        }
    }

    /** Built-in wording is written for kids to read, in plain punctuation: no em dashes. */
    @Test
    void builtInPagesUsePlainPunctuation() {
        PageLibrary library = PageLibrary.load(folder.resolve("none"));
        for (Page page : library.pages()) {
            assertFalse(page.title().contains("—"), page.id());
            for (Section section : page.sections()) {
                for (String line : section.lines()) {
                    assertFalse(line.contains("—") || line.contains(" -- "), page.id() + ": " + line);
                }
            }
        }
    }

    @Test
    void aSectionCanBeForTheKeptBookOnly() {
        PageLibrary library = Fakes.library(folder, Map.of("example-book.yml", "id: example-book\ntier: player\n"
                + "title: Example\norder: 5\nsections:\n  - id: one\n    book-only: true\n    lines: [\"Hi\"]\n"));
        assertTrue(library.get("example-book").sections().getFirst().bookOnly(), library.problems().toString());
    }
}
