package com.extantape.handbook.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extantape.handbook.Fakes;
import com.extantape.handbook.config.HandbookConfig;
import com.extantape.handbook.page.PageLibrary;
import com.extantape.handbook.visibility.Visibility;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReportsTest {
    @TempDir
    Path folder;

    final Fakes.Server server = new Fakes.Server();

    private PageLibrary library() {
        return Fakes.library(folder, Map.of(
                "admin-secret.yml", "id: admin-secret\ntier: admin\ntitle: Example Secret\norder: 300\n"
                        + "sections:\n  - id: one\n    lines: [\"Secret words\"]\n",
                "admin-broken.yml", "id: admin-broken\n  Secret words: ["));
    }

    private List<String> check(String config, boolean withAdmin) {
        return Reports.check(library(), HandbookConfig.parse(config), server, icon -> true, withAdmin);
    }

    @Test
    void checkReportsAWideningRule() {
        List<String> out = check("pages:\n  admin-check:\n    permission: \"\"", true);
        assertTrue(out.stream().anyMatch(l -> l.startsWith("admin-check [admin, built-in] hidden, refused")),
                out.toString());
    }

    @Test
    void checkFindsStalePagesCommandsAndRules() {
        server.missingPlugins.add("Posse");
        server.missingCommands.add("untrust");
        List<String> out = check("pages:\n  example-nothing:\n    enabled: false\n  claims/nope:\n    enabled: false",
                true);
        String all = String.join("\n", out);
        assertTrue(all.contains("circles [player, built-in] hidden, stale: plugin Posse isn't on"), all);
        assertTrue(all.contains("names /untrust, and there's no such command"), all);
        assertTrue(all.contains("rule for example-nothing, and there's no such page"), all);
        assertTrue(all.contains("claims has no such section"), all);
    }

    @Test
    void aBlockedAskerIsToldNothingAboutAdminPages() {
        PageLibrary library = library();
        String config = "pages:\n  admin-secret/one:\n    permission: \"\"\n  admin-secret/gone:\n    enabled: false";
        String check = String.join("\n", Reports.check(library, HandbookConfig.parse(config), server, i -> true, false));
        assertFalse(check.contains("admin-secret ["), check);
        assertFalse(check.contains("Secret words"), check);
        assertFalse(check.contains("Example Secret"), check);
        String why = String.join("\n", Reports.why(library, Fakes.visibility(config),
                new Fakes.Person().grant("handbook.admin"), server, null, false));
        assertFalse(why.contains("admin-secret"), why);
        assertFalse(why.contains("admin-check"), why);
        assertFalse(why.contains("Secret words"), why);
        assertFalse(Reports.known(library, "admin-secret", false));
        assertFalse(Reports.known(library, "admin-check", false));
        // A file that can't be read might be an admin page, so its name isn't given either.
        assertFalse(check.contains("admin-broken"), check);
        assertFalse(why.contains("admin-broken"), why);
        assertFalse(Reports.known(library, "admin-broken", false));
        assertTrue(Reports.known(library, "admin-broken", true));
        assertTrue(check.contains("1 bad files"), check);
        assertTrue(Reports.known(library, "admin-check", true));
    }

    private static boolean mayHear(Fakes.Person asker) {
        return Reports.playerMayHearAboutAdmin(Fakes.visibility("never-admin:\n  groups: [example_kids]"), asker,
                e -> {});
    }

    @Test
    void onlyAPlayerWhoPassesTheAdminLockMayHearAboutAdminPages() {
        assertFalse(mayHear(new Fakes.Person().grant("handbook.manage")));
        Fakes.Person operator = new Fakes.Person().grant("handbook.manage");
        operator.op = true;
        assertFalse(mayHear(operator));
        assertFalse(mayHear(new Fakes.Person().grant("handbook.manage").deny("handbook.admin")));
        assertTrue(mayHear(new Fakes.Person().grant("handbook.manage", "handbook.admin")));
        assertFalse(mayHear(new Fakes.Person().grant("handbook.admin", "handbook.never-admin")));
        assertFalse(mayHear(new Fakes.Person().grant("handbook.admin", "group.example_kids")));
        Fakes.Person broken = new Fakes.Person().grant("handbook.manage", "handbook.admin");
        broken.throwsOn = "handbook.admin"::equals;
        assertFalse(mayHear(broken));
    }

    @Test
    void aManagerWithoutHandbookAdminGetsReportsWithNoAdminPages() {
        PageLibrary library = library();
        String config = "pages:\n  admin-secret/one:\n    permission: \"\"";
        Fakes.Person asker = new Fakes.Person().grant("handbook.manage");
        boolean withAdmin = Reports.playerMayHearAboutAdmin(Fakes.visibility(config), asker, e -> {});
        String all = String.join("\n", Reports.check(library, HandbookConfig.parse(config), server, i -> true, withAdmin))
                + "\n" + String.join("\n", Reports.why(library, Fakes.visibility(config),
                new Fakes.Person().grant("handbook.admin"), server, null, withAdmin));
        for (String secret : new String[] {"admin-secret", "admin-check", "admin-broken", "Secret words",
                "would widen"}) {
            assertFalse(all.contains(secret), secret + " in:\n" + all);
        }
        assertFalse(Reports.known(library, "admin-secret", withAdmin));
        assertFalse(Reports.known(library, "admin-broken", withAdmin));
        assertTrue(Reports.known(library, "claims", withAdmin));
    }

    @Test
    void reloadCountsAdminPagesOnlyForSomeoneWhoMayHearAboutThem() {
        PageLibrary library = library();
        HandbookConfig config = HandbookConfig.parse("pages: {}");
        long all = library.pages().size();
        long players = library.pages().stream().filter(p -> !p.admin()).count();
        assertTrue(players < all);
        assertTrue(Reports.reloaded(library, config, true).startsWith("Handbook reloaded: " + all + " pages"));
        assertTrue(Reports.reloaded(library, config, false).startsWith("Handbook reloaded: " + players + " pages"));
    }

    @Test
    void consoleAdminTextHoldsAdminPagesOnly() {
        String text = String.join("\n", Reports.adminText(library(), HandbookConfig.parse("pages: {}"),
                Fakes.visibility("pages: {}"), server));
        assertTrue(text.contains("Secret words"));
        assertFalse(text.contains("claim"));
    }

    @Test
    void consoleAdminTextKeepsRefusedAndSwitchedOffPagesHidden() {
        for (String config : new String[] {"pages:\n  admin-secret:\n    enabled: true",
                "pages:\n  admin-secret:\n    enabled: false", "pages: ["}) {
            String text = String.join("\n", Reports.adminText(library(), HandbookConfig.parse(config),
                    Fakes.visibility(config), server));
            assertFalse(text.contains("Secret words"), config);
        }
    }

    /** Review finding: why and who name players, worlds and groups, so the never-admin block also shuts them. */
    @Test
    void theNeverAdminBlockAlsoShutsTheManageCommands() {
        Visibility visibility = Fakes.visibility("never-admin:\n  groups: [example_kids]\n");
        List<RuntimeException> failures = new java.util.ArrayList<>();
        assertTrue(Reports.playerMayManage(visibility, new Fakes.Person().grant("handbook.manage"), failures::add));
        assertFalse(Reports.playerMayManage(visibility, new Fakes.Person(), failures::add));
        assertFalse(Reports.playerMayManage(visibility,
                new Fakes.Person().grant("handbook.manage", "handbook.never-admin"), failures::add));
        assertFalse(Reports.playerMayManage(visibility,
                new Fakes.Person().grant("handbook.manage", "group.example_kids"), failures::add));
        assertFalse(Reports.playerMayManage(Fakes.visibility("never-admin: [\n"),
                new Fakes.Person().grant("handbook.manage"), failures::add), "a broken config can't say who's blocked");
        Fakes.Person throwing = new Fakes.Person().grant("handbook.manage");
        throwing.throwsOn = p -> p.equals("handbook.never-admin");
        assertFalse(Reports.playerMayManage(visibility, throwing, failures::add));
        assertEquals(1, failures.size());
    }
}
