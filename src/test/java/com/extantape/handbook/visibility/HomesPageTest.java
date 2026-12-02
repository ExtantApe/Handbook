package com.extantape.handbook.visibility;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extantape.handbook.Fakes;
import com.extantape.handbook.Fakes.Person;
import com.extantape.handbook.page.Needs;
import com.extantape.handbook.page.Page;
import com.extantape.handbook.page.PageLibrary;
import com.extantape.handbook.page.Section;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The homes page (owner decision D365): beds and respawn anchors, the game's own way to set where you come back. */
class HomesPageTest {
    @TempDir
    Path folder;

    PageLibrary library;
    final Fakes.Server server = new Fakes.Server();
    final Person player = new Person();

    @BeforeEach
    void load() {
        library = Fakes.library(folder, Map.of());
    }

    private Visibility.Result decide(String config, boolean book) {
        return Fakes.visibility(config).decide(library.get("homes"), player, server, book);
    }

    private static List<String> text(Visibility.Result result) {
        return result.sections().stream().flatMap(s -> s.lines().stream()).toList();
    }

    @Test
    void itIsABuiltInPlayerPageThatNeedsNothing() {
        Page homes = library.get("homes");
        assertNotNull(homes, library.problems().toString());
        assertFalse(homes.admin());
        assertEquals(Needs.NONE, homes.needs());
        assertNull(homes.permission());
        assertNull(homes.when());
        assertNull(homes.unless());
        for (Section s : homes.sections()) {
            assertEquals(Needs.NONE, s.needs(), s.id());
            assertNull(s.when(), s.id());
            assertNull(s.unless(), s.id());
        }
    }

    @Test
    void itShowsOnAServerWithNoOtherPluginsAndNoPermissions() {
        server.missingPlugins.addAll(List.of("GriefPrevention", "LanternGraves", "Posse"));
        Visibility.Result result = decide("pages: {}", false);
        assertTrue(result.shown(), result.decision().reason());
        assertEquals(List.of("bed", "anchor", "lost"),
                result.sections().stream().map(Visibility.ShownSection::id).toList());
    }

    @Test
    void childrenUnderTheNeverAdminBlockStillSeeIt() {
        player.grant("handbook.never-admin", "group.example_kids");
        assertTrue(Fakes.visibility("pages: {}\nnever-admin:\n  groups: [example_kids]")
                .decide(library.get("homes"), player, server, false).shown());
    }

    @Test
    void itTeachesBedsAndRespawnAnchors() {
        String all = String.join("\n", text(decide("pages: {}", false))).toLowerCase();
        for (String word : List.of("spawn point", "bed", "respawn anchor", "glowstone", "nether", "overworld")) {
            assertTrue(all.contains(word), word);
        }
    }

    @Test
    void itSaysTheSameOnScreenInTheKeptBookAndInEveryWorld() {
        List<String> onScreen = text(decide("pages: {}", false));
        assertEquals(onScreen, text(decide("pages: {}", true)));
        player.world = "example_nether";
        server.facts.put("gp.claims.here", false);
        server.facts.put("lg.graves.here", false);
        assertEquals(onScreen, text(decide("pages: {}", false)));
        assertEquals(onScreen, text(decide("pages: {}", true)));
    }

    @Test
    void configRulesCanHideItLikeAnyOtherPage() {
        player.grant("group.example_b");
        for (String rule : List.of("enabled: false", "permission: example.none", "groups-any: [example_a]",
                "groups-none: [example_b]", "worlds: [example_elsewhere]", "hide-in-worlds: [example_world]",
                "plugins: [ExampleMissing]")) {
            server.missingPlugins.add("ExampleMissing");
            assertFalse(decide("pages:\n  homes:\n    " + rule, false).shown(), rule);
        }
    }

    @Test
    void aRuleCanHideOneSection() {
        Visibility.Result result = decide("pages:\n  homes/anchor:\n    enabled: false", false);
        assertEquals(List.of("bed", "lost"), result.sections().stream().map(Visibility.ShownSection::id).toList());
    }

    @Test
    void aBadRuleForItHidesItAndNothingElse() {
        String config = "pages:\n  homes:\n    enabled: maybe";
        assertFalse(decide(config, false).shown());
        assertTrue(Fakes.visibility(config).decide(library.get("claims"), player, server, false).shown());
    }
}
