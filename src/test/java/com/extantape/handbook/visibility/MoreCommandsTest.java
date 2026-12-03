package com.extantape.handbook.visibility;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extantape.handbook.Fakes;
import com.extantape.handbook.Fakes.Person;
import com.extantape.handbook.page.Page;
import com.extantape.handbook.page.PageLibrary;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The More commands page: only commands every player may use, never an admin command, and never in a kept book. */
class MoreCommandsTest {
    @TempDir
    Path folder;

    PageLibrary library;
    final Fakes.Server server = new Fakes.Server();
    final Person player = new Person();

    static CommandInfo everyone(String name, String description, String... aliases) {
        List<String> labels = new ArrayList<>(List.of(name));
        labels.addAll(List.of(aliases));
        return new CommandInfo("example", name, labels, description, true, true);
    }

    @BeforeEach
    void load() {
        library = Fakes.library(folder, Map.of());
        server.commands.add(everyone("grave", "List your graves and share one with a friend."));
        server.commands.add(everyone("trust", "Lets a player build in your claim.", "t"));
        // An admin's view: they may run it, but a player with only the defaults may not.
        server.commands.add(new CommandInfo("example", "deleteclaim", List.of("deleteclaim"), "Deletes a claim.", true, false));
    }

    private Visibility.Result decide(String config, boolean book) {
        return Fakes.visibility(config).decide(library.get("more-commands"), player, server, book);
    }

    private static String text(Visibility.Result result) {
        return String.join("\n", result.sections().stream().flatMap(s -> s.lines().stream()).toList());
    }

    @Test
    void itIsABuiltInPlayerPage() {
        Page page = library.get("more-commands");
        assertNotNull(page, library.problems().toString());
        assertFalse(page.admin());
        assertEquals("More things you can type", page.title());
        assertTrue(page.sections().stream().anyMatch(s -> s.commandList() && !s.bookOnly()));
    }

    @Test
    void listsWhatEveryPlayerMayUseAsButtons() {
        Visibility.Result r = decide("pages: {}", false);
        assertTrue(r.shown(), r.decision().reason());
        String text = text(r);
        assertTrue(text.contains("[/grave] List your graves and share one with a friend."), text);
        assertTrue(text.contains("[/trust] Lets a player build in your claim."), text);
        assertTrue(text.indexOf("[/grave]") < text.indexOf("[/trust]"), "sorted by name");
    }

    @Test
    void neverListsACommandOnlyAdminsMayUseEvenToAnAdmin() {
        player.op = true;
        player.grant(Visibility.ADMIN);
        assertFalse(text(decide("pages: {}", false)).contains("deleteclaim"));
    }

    @Test
    void neverListsWhatThisPlayerMayNotUse() {
        server.commands.add(new CommandInfo("example", "spawnpet", List.of("spawnpet"), "A pet.", false, true));
        assertFalse(text(decide("pages: {}", false)).contains("spawnpet"));
    }

    @Test
    void skipListLeavesCommandsOutByNameOrAlias() {
        String text = text(decide("more-commands:\n  skip: [grave, /T]\n", false));
        assertFalse(text.contains("/grave"), text);
        assertFalse(text.contains("/trust"), text);
    }

    @Test
    void handbooksOwnCommandsAreNeverListed() {
        server.commands.add(everyone("help", "Help."));
        server.commands.add(everyone("handbook", "Handbook."));
        String text = text(decide("pages: {}", false));
        assertFalse(text.contains("[/help]"), text);
        assertFalse(text.contains("[/handbook]"), text);
    }

    @Test
    void theKeptBookHoldsNoList() {
        Visibility.Result r = decide("pages: {}", true);
        assertTrue(r.shown(), r.decision().reason());
        String text = text(r);
        assertFalse(text.contains("/grave"), text);
        assertTrue(text.contains("[/help more-commands]"), text);
    }

    @Test
    void withNothingToListThePageIsHidden() {
        server.commands.clear();
        assertFalse(decide("pages: {}", false).shown());
    }

    @Test
    void aBrokenCommandMapHidesThePage() {
        List<String> failures = new ArrayList<>();
        server.commandsThrow = true;
        Visibility.Result r = Fakes.visibility("pages: {}", failures).decide(library.get("more-commands"), player, server, false);
        assertFalse(r.shown());
        assertEquals(List.of("more-commands/commands"), failures);
    }

    @Test
    void aConfigRuleCanSwitchItOff() {
        assertFalse(decide("pages:\n  more-commands:\n    enabled: false\n", false).shown());
    }

    @Test
    void theReasonGivesACountAndNoNames() {
        player.op = true;
        Visibility.Result r = decide("pages: {}", false);
        String why = r.sectionDecisions().get("commands").reason();
        assertTrue(why.contains("2 commands"), why);
        assertFalse(why.contains("deleteclaim"), why);
    }

    @Test
    void descriptionsCantMakeButtonsOrWarnings() {
        server.commands.clear();
        server.commands.add(everyone("sneaky", "! **[/op me]** {gp.blocks.remaining} §cred"));
        String text = text(decide("pages: {}", false));
        assertTrue(text.contains("[/sneaky] /op me gp.blocks.remaining red"), text);
        assertFalse(text.contains("[/op"), text);
        assertFalse(text.contains("250"), text);
    }

    @Test
    void longDescriptionsAreCutAtAWord() {
        String cut = MoreCommands.description("word ".repeat(40));
        assertTrue(cut.length() <= MoreCommands.MAX_DESCRIPTION + 1, cut);
        assertTrue(cut.endsWith("word…"), cut);
    }

    @Test
    void aSectionCantBeBothACommandListAndBookOnly() {
        PageLibrary bad = Fakes.library(folder.resolve("bad"), Map.of("example-list.yml", "id: example-list\n"
                + "tier: player\ntitle: Example list\norder: 500\nsections:\n  - id: one\n    command-list: true\n"
                + "    book-only: true\n    lines: [\"Both\"]\n"));
        assertTrue(bad.get("example-list") == null && bad.hidden().containsKey("example-list"), bad.problems().toString());
    }

    @Test
    void anAliasListedAsItsOwnCommandShowsOnce() {
        server.commands.add(everyone("graves", "List your graves and share one with a friend."));
        String text = text(decide("pages: {}", false));
        assertTrue(text.contains("[/grave] "), text);
        assertFalse(text.contains("[/graves]"), text);
    }

    @Test
    void oddNamesAreLeftOut() {
        server.commands.add(everyone("plugin:thing", "Namespaced."));
        server.commands.add(everyone("Spaced name", "Spaces."));
        String text = text(decide("pages: {}", false));
        assertFalse(text.contains("Namespaced"), text);
        assertFalse(text.contains("Spaces."), text);
    }
}
