package com.extantape.handbook.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * {@code plugins/Handbook/config.yml}. How much a mistake hides depends on how much can still be trusted:
 * <ul>
 * <li>The file can't be read as YAML, or its top level or {@code pages} list isn't understood: there's no telling
 * which pages had rules, so every page is hidden ({@link #broken()}).</li>
 * <li>One rule is wrong: that page or section is hidden ({@link #badRules()}).</li>
 * <li>The {@code never-admin} part is wrong: every admin page is hidden ({@link #adminBroken()}).</li>
 * </ul>
 */
public record HandbookConfig(String broken, String adminBroken, Map<String, Rule> rules, Map<String, String> badRules,
                             String neverAdminPermission, List<String> neverAdminGroups, List<String> skipCommands,
                             boolean giveOnFirstJoin, boolean giveOnRespawn, List<String> problems) {

    /** Said when config.yml has gone, so the server log says how to get it back. */
    static final String MISSING = "config.yml is missing. Handbook writes one only on its first start, when "
            + "plugins/Handbook doesn't exist yet. To get the default back, copy config.yml out of the Handbook jar";

    /**
     * Whether this is Handbook's first start on this server, the only time the default config.yml is written. Later,
     * a missing config.yml hides every page until it's put back. Writing the default again would quietly drop the
     * server's never-admin groups and narrowing rules.
     */
    public static boolean isFirstStart(Path dataFolder) {
        return !Files.exists(dataFolder, LinkOption.NOFOLLOW_LINKS);
    }

    public static HandbookConfig load(Path file) {
        String text;
        try {
            if (Files.size(file) > 256 * 1024) return unreadable("it's bigger than 256 KB");
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (NoSuchFileException e) {
            return unreadable(MISSING);
        } catch (IOException e) {
            return unreadable("the file can't be opened (" + e.getClass().getSimpleName() + ")");
        }
        return parse(text);
    }

    public static HandbookConfig unreadable(String why) {
        return new HandbookConfig(why, why, Map.of(), Map.of(), null, List.of(), List.of(), false, false,
                List.of("config.yml can't be used, so every page is hidden: " + why));
    }

    public static HandbookConfig parse(String text) {
        Map<String, Object> top;
        Map<String, Object> pages;
        try {
            Object loaded = StrictYaml.load(text);
            if (loaded == null) return unreadable("the file is empty");
            top = StrictYaml.map(loaded, "config.yml");
            StrictYaml.onlyKeys(top, "config.yml", "pages", "more-commands", "never-admin", "book");
            pages = top.get("pages") == null ? Map.of() : StrictYaml.map(top.get("pages"), "pages");
        } catch (RuntimeException e) {
            return unreadable(e.getMessage());
        }
        List<String> problems = new ArrayList<>();

        Map<String, Rule> rules = new LinkedHashMap<>();
        Map<String, String> badRules = new LinkedHashMap<>();
        pages.forEach((key, value) -> {
            try {
                rules.put(key, Rule.parse(value, "pages." + key));
            } catch (RuntimeException e) {
                badRules.put(key, e.getMessage());
                problems.add("The rule for " + key + " can't be read, so it's hidden: " + e.getMessage());
            }
        });

        String adminBroken = null;
        String neverPermission = null;
        List<String> neverGroups = List.of();
        if (top.containsKey("never-admin")) {
            try {
                Map<String, Object> n = StrictYaml.map(top.get("never-admin"), "never-admin");
                StrictYaml.onlyKeys(n, "never-admin", "permission", "groups");
                if (n.containsKey("permission")) {
                    neverPermission = StrictYaml.text(n.get("permission"), "never-admin.permission").strip();
                    if (neverPermission.isEmpty()) throw new StrictYaml.Invalid("never-admin.permission is empty");
                }
                if (n.containsKey("groups")) {
                    neverGroups = StrictYaml.texts(n.get("groups"), "never-admin.groups").stream()
                            .map(g -> g.strip().toLowerCase(Locale.ROOT)).toList();
                }
            } catch (RuntimeException e) {
                adminBroken = e.getMessage();
                problems.add("never-admin can't be read, so every admin page is hidden: " + e.getMessage());
            }
        }

        List<String> skip = List.of();
        if (top.containsKey("more-commands")) {
            try {
                Map<String, Object> m = StrictYaml.map(top.get("more-commands"), "more-commands");
                StrictYaml.onlyKeys(m, "more-commands", "skip");
                if (m.containsKey("skip")) skip = StrictYaml.texts(m.get("skip"), "more-commands.skip");
            } catch (RuntimeException e) {
                problems.add("more-commands can't be read: " + e.getMessage());
            }
        }

        // A switch that can't be read stays off.
        boolean firstJoin = true;
        boolean respawn = true;
        if (top.containsKey("book")) {
            try {
                Map<String, Object> b = StrictYaml.map(top.get("book"), "book");
                StrictYaml.onlyKeys(b, "book", "give-on-first-join", "give-on-respawn");
                if (b.containsKey("give-on-first-join")) {
                    firstJoin = StrictYaml.flag(b.get("give-on-first-join"), "book.give-on-first-join");
                }
                if (b.containsKey("give-on-respawn")) {
                    respawn = StrictYaml.flag(b.get("give-on-respawn"), "book.give-on-respawn");
                }
            } catch (RuntimeException e) {
                firstJoin = false;
                respawn = false;
                problems.add("book can't be read, so Handbooks aren't handed out by themselves: " + e.getMessage());
            }
        }
        return new HandbookConfig(null, adminBroken, Map.copyOf(rules), Map.copyOf(badRules), neverPermission,
                neverGroups, skip, firstJoin, respawn, List.copyOf(problems));
    }
}
