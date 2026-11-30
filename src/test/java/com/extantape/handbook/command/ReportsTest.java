package com.extantape.handbook.command;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extantape.handbook.Fakes;
import com.extantape.handbook.config.HandbookConfig;
import com.extantape.handbook.page.PageLibrary;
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
}
