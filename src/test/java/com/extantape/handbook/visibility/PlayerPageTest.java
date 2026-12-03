package com.extantape.handbook.visibility;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extantape.handbook.Fakes;
import com.extantape.handbook.Fakes.Person;
import com.extantape.handbook.page.PageLibrary;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlayerPageTest {
    @TempDir
    Path folder;

    PageLibrary library;
    final Fakes.Server server = new Fakes.Server();
    final Person player = new Person().grant("lanterngraves.use", "posse.circles");

    @BeforeEach
    void load() {
        library = Fakes.library(folder, Map.of());
    }

    private Visibility.Result decide(String config, String id) {
        return Fakes.visibility(config).decide(library.get(id), player, server, false);
    }

    private static List<String> text(Visibility.Result result) {
        return result.sections().stream().flatMap(s -> s.lines().stream()).toList();
    }

    @Test
    void factsAreFilledIn() {
        assertTrue(text(decide("pages: {}", "claims")).contains("You have **250** claim blocks."));
    }

    @Test
    void aMissingOrBrokenFactHidesOnlyItsSection() {
        server.facts.remove("gp.blocks.remaining");
        server.brokenFacts.add("gp.tool.inspect");
        Visibility.Result result = decide("pages: {}", "claims");
        assertTrue(result.shown());
        assertEquals(List.of("shovel"), result.sections().stream().map(Visibility.ShownSection::id).toList());
        assertTrue(text(result).stream().noneMatch(l -> l.contains("{")));
    }

    @Test
    void anUnreadableWhenHidesThePage() {
        server.facts.put("gp.claims.here", "yes");
        assertFalse(decide("pages: {}", "claims").shown());
        server.facts.remove("gp.claims.here");
        assertFalse(decide("pages: {}", "claims").shown());
        server.brokenFacts.add("gp.claims.here");
        assertFalse(decide("pages: {}", "claims").shown());
    }

    @Test
    void gravesTextFollowsTheWorld() {
        assertTrue(text(decide("pages: {}", "graves")).contains("**[/grave]** lists your graves."));
        server.facts.put("lg.graves.here", false);
        assertEquals(List.of("**[/grave]** lists your graves.",
                "! This world has no graves. What you drop when you die lands where you died. It doesn't last, so pick it up soon.",
                "! If it falls into the void, it's gone."),
                text(decide("pages: {}", "graves")));
        server.facts.remove("lg.graves.here");
        assertEquals(List.of("**[/grave]** lists your graves."), text(decide("pages: {}", "graves")),
                "unknown must not claim either way");
    }

    @Test
    void theKeptBookLeavesOutNumbersThatMove() {
        Visibility.Result result = Fakes.visibility("pages: {}").decide(library.get("claims"), player, server, true);
        assertTrue(text(result).stream().noneMatch(l -> l.contains("250")));
        assertTrue(text(result).stream().anyMatch(l -> l.contains("golden shovel")));
    }

    @Test
    void aWidenedPageStillNeedsItsPlugin() {
        server.missingPlugins.add("LanternGraves");
        Person nobody = new Person();
        Visibility.Result result = Fakes.visibility("pages:\n  graves:\n    permission: \"\"\n    enabled: true")
                .decide(library.get("graves"), nobody, server, false);
        assertEquals("plugin LanternGraves isn't on", result.decision().reason());
    }

    @Test
    void aRuleCanDropOrReplaceAPlayerPagesPermission() {
        Person nobody = new Person();
        assertFalse(Fakes.visibility("pages: {}").decide(library.get("graves"), nobody, server, false).shown());
        assertTrue(Fakes.visibility("pages:\n  graves:\n    permission: \"\"")
                .decide(library.get("graves"), nobody, server, false).shown());
        assertFalse(Fakes.visibility("pages:\n  graves:\n    permission: example.other")
                .decide(library.get("graves"), player, server, false).shown());
    }

    @Test
    void everyKindOfRuleNarrows() {
        for (String rule : List.of("enabled: false", "permission: example.none", "groups-any: [example_a]",
                "groups-any: []", "worlds: [example_elsewhere]", "worlds: []", "hide-in-worlds: [Example_World]",
                "plugins: [ExampleMissing]")) {
            server.missingPlugins.add("ExampleMissing");
            assertFalse(decide("pages:\n  claims:\n    " + rule, "claims").shown(), rule);
        }
        player.grant("group.example_b");
        assertFalse(decide("pages:\n  claims:\n    groups-none: [example_b]", "claims").shown());
    }

    @Test
    void aBadRuleHidesOnlyItsOwnPageOrSection() {
        String config = "pages:\n  claims:\n    enabled: maybe\n  graves/list:\n    colour: red";
        assertFalse(decide(config, "claims").shown());
        assertTrue(decide(config, "claims-more").shown());
        Visibility.Result graves = decide(config, "graves");
        assertEquals(List.of("grave"), graves.sections().stream().map(Visibility.ShownSection::id).toList());
    }

    @Test
    void aPageWithNothingLeftIsHidden() {
        assertFalse(decide("pages:\n  claims-trust/share:\n    enabled: false\n  claims-trust/list:\n"
                + "    enabled: false", "claims-trust").shown());
    }
}
