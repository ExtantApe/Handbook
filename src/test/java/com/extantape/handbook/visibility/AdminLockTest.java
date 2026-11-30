package com.extantape.handbook.visibility;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extantape.handbook.Fakes;
import com.extantape.handbook.Fakes.Person;
import com.extantape.handbook.config.HandbookConfig;
import com.extantape.handbook.page.Page;
import com.extantape.handbook.page.PageLibrary;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Nobody sees an admin page unless every lock says yes. */
class AdminLockTest {
    @TempDir
    Path folder;

    PageLibrary library;
    Page admin;
    final Fakes.Server server = new Fakes.Server();

    @BeforeEach
    void load() {
        library = Fakes.library(folder, Map.of());
        admin = library.get("admin-check");
    }

    private boolean sees(String config, Person person) {
        return Fakes.visibility(config).decide(admin, person, server, false).shown();
    }

    private static Person adminPerson() {
        return new Person().grant(Visibility.ADMIN);
    }

    @Test
    void onlyTheAdminPermissionShowsIt() {
        assertTrue(sees("pages: {}", adminPerson()));
        assertFalse(sees("pages: {}", new Person()));
    }

    @Test
    void operatorWithoutThePermissionSeesNothing() {
        Person op = new Person();
        op.op = true;
        assertFalse(sees("pages: {}", op));
        assertFalse(sees("never-admin:\n  groups: [example_kids]", op));
    }

    @Test
    void neverAdminBeatsAdmin() {
        Person kid = adminPerson().grant(Visibility.NEVER_ADMIN);
        Visibility.Result result = Fakes.visibility("pages: {}").decide(admin, kid, server, false);
        assertFalse(result.shown());
        assertEquals("never-admin permission", result.decision().reason());
        assertTrue(result.sections().isEmpty());
    }

    @Test
    void blockedGroupAloneIsEnough() {
        Person kid = adminPerson().grant("group.example_kids");
        assertFalse(sees("never-admin:\n  groups: [Example_Kids]", kid));
        assertTrue(sees("never-admin:\n  groups: [example_other]", kid));
    }

    @Test
    void operatorIsNotCountedInAGroupNobodyGaveThem() {
        Person op = adminPerson();
        op.op = true;
        assertTrue(sees("never-admin:\n  groups: [example_kids]", op));
    }

    @Test
    void anExtraPermissionAddsToTheBuiltInOne() {
        String config = "never-admin:\n  permission: example.block";
        assertFalse(sees(config, adminPerson().grant("example.block")));
        assertFalse(sees(config, adminPerson().grant(Visibility.NEVER_ADMIN)));
    }

    /** Every way a config could try to hand an admin page to someone who isn't an admin. */
    @ParameterizedTest
    @ValueSource(strings = {
            "pages:\n  admin-check:\n    permission: \"\"",
            "pages:\n  admin-check:\n    permission: some.other.node",
            "pages:\n  admin-check:\n    groups-any: [example_everyone]",
            "pages:\n  admin-check:\n    enabled: true",
            "pages:\n  admin-check/commands:\n    permission: \"\"",
            "pages:\n  admin-check/commands:\n    enabled: true",
            "pages:\n  admin-check:\n    permission: some.other.node\n    groups-any: [example_everyone]",
    })
    void configCannotWidenAnAdminPage(String config) {
        Person plain = new Person().grant("some.other.node", "group.example_everyone");
        assertFalse(sees(config, plain));
        // The page stays hidden from real admins too, until the rule is fixed.
        assertFalse(sees(config, adminPerson().grant("some.other.node", "group.example_everyone")));
        assertNotNull(Visibility.refusal(admin, HandbookConfig.parse(config)));
        // A kid is refused as well.
        assertFalse(sees(config, adminPerson().grant(Visibility.NEVER_ADMIN, "group.example_everyone")));
    }

    @Test
    void narrowingAnAdminPageWorks() {
        String config = "pages:\n  admin-check:\n    permission: handbook.admin\n    groups-any: [example_leads]";
        assertNull(Visibility.refusal(admin, HandbookConfig.parse(config)));
        assertTrue(sees(config, adminPerson().grant("group.example_leads")));
        assertFalse(sees(config, adminPerson()));
        assertFalse(sees(config, new Person().grant("group.example_leads")));
        assertFalse(sees("pages:\n  admin-check:\n    enabled: false", adminPerson()));
        assertFalse(sees("pages:\n  admin-check:\n    hide-in-worlds: [example_world]", adminPerson()));
    }

    @Test
    void anUnreadableRuleOnAnAdminPageOrItsSectionHidesIt() {
        assertFalse(sees("pages:\n  admin-check:\n    permision: handbook.admin", adminPerson()));
        assertFalse(sees("pages:\n  admin-check/commands:\n    worlds: example_world", adminPerson()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"pages: [", "", "pagez: {}", "pages: 4", "pages: {}\npages: {}", "just words"})
    void aConfigThatCannotBeReadHidesEveryAdminPage(String config) {
        Visibility visibility = Fakes.visibility(config);
        assertFalse(visibility.decide(admin, adminPerson(), server, false).shown());
        assertNotNull(visibility.neverAdmin(adminPerson()));
        // And every other page, since there's no telling which had rules.
        library.pages().forEach(p -> assertFalse(
                visibility.decide(p, adminPerson(), server, false).shown(), p.id()));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "never-admin: [example_kids]",
            "never-admin:\n  group: [example_kids]",
            "never-admin:\n  groups: example_kids",
            "never-admin:\n  permission: \"\"",
            "never-admin:\n",
    })
    void aBadNeverAdminBlockHidesAdminPagesOnly(String config) {
        Visibility visibility = Fakes.visibility(config);
        assertFalse(visibility.decide(admin, adminPerson(), server, false).shown());
        assertTrue(visibility.decide(library.get("graves"),
                new Person().grant("lanterngraves.use"), server, false).shown());
    }

    @ParameterizedTest
    @ValueSource(strings = {Visibility.ADMIN, Visibility.NEVER_ADMIN, "group.example_kids", "example.block"})
    void aPermissionCheckThatThrowsHidesThePage(String broken) {
        Person person = adminPerson();
        person.throwsOn = broken::equals;
        List<String> failures = new ArrayList<>();
        Visibility visibility = Fakes.visibility(
                "never-admin:\n  permission: example.block\n  groups: [example_kids]", failures);
        assertFalse(visibility.decide(admin, person, server, false).shown());
        assertEquals(List.of("admin-check"), failures);
    }
}
