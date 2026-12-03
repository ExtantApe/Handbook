package com.extantape.handbook.page;

import com.extantape.handbook.config.StrictYaml;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Turns one page file into a {@link Page}, or says why it can't. */
public final class PageParser {
    static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9-]{0,39}");
    /** Words {@code /help} uses itself, so no page can take them. */
    static final Set<String> RESERVED = Set.of("book", "all");

    private PageParser() {}

    public static Page parse(String text, boolean builtIn) {
        Map<String, Object> m = StrictYaml.map(StrictYaml.load(text), "the page");
        StrictYaml.onlyKeys(m, "the page", "id", "tier", "title", "icon", "order", "needs", "permission", "when",
                "unless", "sections");
        String id = id(m.get("id"), "id");
        if (RESERVED.contains(id)) throw new StrictYaml.Invalid("id '" + id + "' is used by /help itself");
        Tier tier = tier(m.get("tier"));
        String title = StrictYaml.text(m.get("title"), "title").strip();
        if (title.isEmpty() || title.length() > 60) throw new StrictYaml.Invalid("title must be 1 to 60 characters");
        String icon = m.containsKey("icon") ? StrictYaml.text(m.get("icon"), "icon").toUpperCase(Locale.ROOT) : "BOOK";
        if (!(m.get("order") instanceof Integer order)) throw new StrictYaml.Invalid("order must be a whole number");
        String permission = optional(m, "permission");
        Needs needs = needs(m);
        String when = optional(m, "when");
        String unless = optional(m, "unless");
        if (!(m.get("sections") instanceof List<?> raw) || raw.isEmpty()) {
            throw new StrictYaml.Invalid("sections must be a list with at least one section");
        }
        List<Section> sections = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Object item : raw) {
            Map<String, Object> s = StrictYaml.map(item, "a section");
            StrictYaml.onlyKeys(s, "a section", "id", "lines", "needs", "when", "unless", "book-only",
                    "command-list");
            String sid = id(s.get("id"), "a section id");
            if (!seen.add(sid)) throw new StrictYaml.Invalid("two sections are called " + sid);
            List<String> lines = StrictYaml.texts(s.get("lines"), "lines in section " + sid);
            if (lines.isEmpty()) throw new StrictYaml.Invalid("section " + sid + " has no lines");
            boolean bookOnly = s.containsKey("book-only")
                    && StrictYaml.flag(s.get("book-only"), "book-only in section " + sid);
            boolean commandList = s.containsKey("command-list")
                    && StrictYaml.flag(s.get("command-list"), "command-list in section " + sid);
            // The list changes with every plugin added or removed, so a kept book could never hold it.
            if (bookOnly && commandList) {
                throw new StrictYaml.Invalid("section " + sid + " can't be both book-only and a command-list");
            }
            sections.add(new Section(sid, lines, needs(s), optional(s, "when"), optional(s, "unless"), bookOnly,
                    commandList));
        }
        return new Page(id, tier, title, icon, order, needs, permission, when, unless, sections, builtIn);
    }

    private static String id(Object value, String what) {
        String id = StrictYaml.text(value, what);
        if (!ID.matcher(id).matches()) {
            throw new StrictYaml.Invalid(what + " must be lowercase letters, numbers and hyphens: " + id);
        }
        return id;
    }

    private static Tier tier(Object value) {
        if ("player".equals(value)) return Tier.PLAYER;
        if ("admin".equals(value)) return Tier.ADMIN;
        throw new StrictYaml.Invalid("tier must be player or admin");
    }

    /** A setting that may be left out. Written but empty or blank is a mistake, not "none". */
    private static String optional(Map<String, Object> m, String key) {
        if (!m.containsKey(key)) return null;
        String value = StrictYaml.text(m.get(key), key);
        if (value.isBlank()) throw new StrictYaml.Invalid(key + " is empty; leave the line out instead");
        return value.strip();
    }

    private static Needs needs(Map<String, Object> owner) {
        if (!owner.containsKey("needs")) return Needs.NONE;
        Map<String, Object> n = StrictYaml.map(owner.get("needs"), "needs");
        StrictYaml.onlyKeys(n, "needs", "plugins", "commands");
        return new Needs(n.containsKey("plugins") ? StrictYaml.texts(n.get("plugins"), "needs.plugins") : List.of(),
                n.containsKey("commands") ? StrictYaml.texts(n.get("commands"), "needs.commands").stream()
                        .map(c -> (c.startsWith("/") ? c.substring(1) : c).toLowerCase(Locale.ROOT)).toList() : List.of());
    }
}
