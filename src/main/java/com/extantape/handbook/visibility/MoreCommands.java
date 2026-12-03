package com.extantape.handbook.visibility;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * The lines of the More commands list. A command is listed only when this viewer may run it and so may a player with
 * nothing but the default permissions, so an admin reading a player page never sees an admin command there. Anything
 * the server leaves unclear counts as no.
 */
public final class MoreCommands {
    /** Handbook's own commands. The menu already offers them. */
    static final Set<String> ALWAYS_SKIPPED = Set.of("help", "handbook");
    /** About the width of two lines in a book. Longer descriptions are cut at a word. */
    static final int MAX_DESCRIPTION = 70;
    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]{1,32}");
    private static final Pattern COLOR_CODE = Pattern.compile("§.?");
    /** Characters that mean something in page markup or placeholders, so a description can't make a button. */
    private static final Pattern MARKUP = Pattern.compile("[*\\[\\]{}<>]");

    private MoreCommands() {}

    /** @param skip command names or aliases from {@code more-commands.skip}, with or without a slash. */
    public static List<String> lines(List<CommandInfo> commands, List<String> skip) {
        Set<String> skipped = new HashSet<>(ALWAYS_SKIPPED);
        for (String s : skip) skipped.add(label(s));
        TreeMap<String, String> listed = new TreeMap<>();
        Map<String, String> firstWith = new HashMap<>();
        Map<String, String> sameAs = new HashMap<>();
        for (CommandInfo c : commands) {
            if (c == null || !c.viewerMay() || !c.everyPlayerMay()) continue;
            String name = label(c.name());
            if (!NAME.matcher(name).matches() || skipped.contains(name)) continue;
            if (c.labels().stream().map(MoreCommands::label).anyMatch(skipped::contains)) continue;
            String text = description(c.description());
            listed.put(name, text.isEmpty() ? "[/" + name + "]" : "[/" + name + "] " + text);
            // Paper lists a Brigadier alias as a command of its own, with the same description. Keep the first name.
            String same = c.plugin() + "\n" + text;
            if (!text.isEmpty()) firstWith.merge(same, name, (a, b) -> a.compareTo(b) <= 0 ? a : b);
            sameAs.put(name, same);
        }
        listed.keySet().removeIf(name -> sameAs.containsKey(name) && firstWith.containsKey(sameAs.get(name))
                && !firstWith.get(sameAs.get(name)).equals(name));
        return new ArrayList<>(listed.values());
    }

    /** The plugin's own description, made safe and short. Empty if there's nothing readable. */
    static String description(String raw) {
        if (raw == null) return "";
        String text = COLOR_CODE.matcher(raw).replaceAll("");
        text = MARKUP.matcher(text).replaceAll("");
        text = text.replaceAll("\\s+", " ").strip();
        while (text.startsWith("!")) text = text.substring(1).strip();
        if (text.length() <= MAX_DESCRIPTION) return text;
        int cut = text.lastIndexOf(' ', MAX_DESCRIPTION - 1);
        if (cut < MAX_DESCRIPTION / 2) cut = MAX_DESCRIPTION - 1;
        return text.substring(0, cut).strip() + "…";
    }

    private static String label(String raw) {
        String s = raw == null ? "" : raw.strip().toLowerCase(Locale.ROOT);
        return s.startsWith("/") ? s.substring(1) : s;
    }
}
