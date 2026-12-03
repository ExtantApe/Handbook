package com.extantape.handbook.page;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Every page there is: the jar's own, then the server's from {@code plugins/Handbook/pages}, which replace built-in
 * pages by id. A server file must be named after its page's id, so a file that can't be read still says which one
 * page to hide.
 */
public final class PageLibrary {
    /** The pages shipped in the jar, under {@code /pages/}. */
    public static final List<String> BUILT_IN = List.of("contents", "homes", "claims", "claims-trust", "claims-more",
            "graves", "circles", "more-commands", "admin-check");

    private static final long MAX_FILE_BYTES = 64 * 1024;

    private final Map<String, Page> pages = new LinkedHashMap<>();
    private final Map<String, String> hidden = new LinkedHashMap<>();
    private final List<String> problems = new ArrayList<>();

    private PageLibrary() {}

    /** Loaded pages, in menu order. */
    public List<Page> pages() {
        return pages.values().stream().sorted(Comparator.comparingInt(Page::order).thenComparing(Page::id)).toList();
    }

    public Page get(String id) {
        return pages.get(id);
    }

    /** Pages hidden because their file is bad or refused, by id, with why. */
    public Map<String, String> hidden() {
        return Collections.unmodifiableMap(hidden);
    }

    /** One line for each thing wrong, for the log and for {@code handbook check}. */
    public List<String> problems() {
        return List.copyOf(problems);
    }

    public static PageLibrary load(Path serverPages) {
        Map<String, String> builtIns = new LinkedHashMap<>();
        for (String id : BUILT_IN) {
            try (InputStream in = PageLibrary.class.getResourceAsStream("/pages/" + id + ".yml")) {
                builtIns.put(id, in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException e) {
                builtIns.put(id, "");
            }
        }
        return load(builtIns, serverPages);
    }

    static PageLibrary load(Map<String, String> builtIns, Path serverPages) {
        PageLibrary library = new PageLibrary();
        builtIns.forEach((id, text) -> {
            try {
                Page page = PageParser.parse(text, true);
                library.pages.put(page.id(), page);
            } catch (RuntimeException e) {
                library.hide(id, "built-in page can't be read: " + e.getMessage());
            }
        });
        library.addServerPages(serverPages);
        return library;
    }

    private void addServerPages(Path folder) {
        if (!Files.exists(folder, LinkOption.NOFOLLOW_LINKS)) return; // No server pages is fine.
        List<Path> files;
        try (Stream<Path> list = Files.list(folder)) {
            files = list.filter(p -> !p.getFileName().toString().startsWith(".")).sorted().toList();
        } catch (IOException e) {
            // There's no telling which built-in pages the server meant to replace, so none of them are safe to show.
            pages.clear();
            problems.add("The pages folder can't be read, so every page is hidden: " + e.getClass().getSimpleName());
            return;
        }
        Map<String, Page> original = new LinkedHashMap<>(pages);
        Map<String, String> claimedBy = new LinkedHashMap<>();
        for (Path file : files) {
            String name = file.getFileName().toString();
            int dot = name.lastIndexOf('.');
            String ending = dot < 0 ? "" : name.substring(dot + 1);
            if (!ending.equalsIgnoreCase("yml") && !ending.equalsIgnoreCase("yaml")) {
                problems.add("pages/" + name + ": ignored, because page files end in .yml");
                continue;
            }
            String stem = name.substring(0, dot);
            String key = stem.toLowerCase(Locale.ROOT);
            if (claimedBy.containsKey(key)) {
                hide(key, "two files are named " + key + ": " + claimedBy.get(key) + " and " + name);
                continue;
            }
            claimedBy.put(key, name);
            Page page;
            try {
                if (Files.size(file) > MAX_FILE_BYTES) throw new IOException("bigger than 64 KB");
                page = PageParser.parse(Files.readString(file, StandardCharsets.UTF_8), false);
            } catch (IOException | RuntimeException e) {
                hide(key, "pages/" + name + " can't be read: " + e.getMessage());
                continue;
            }
            if (!page.id().equals(stem)) {
                String why = "pages/" + name + " holds id '" + page.id() + "'; the file must be named after the id";
                hide(key, why);
                hide(page.id(), why);
                continue;
            }
            Page replaced = original.get(key);
            if (replaced != null && replaced.admin() && !page.admin()) {
                hide(key, "refused: pages/" + name + " would turn a built-in admin page into a player page");
                continue;
            }
            if (!hidden.containsKey(key)) pages.put(key, page);
        }
    }

    private void hide(String id, String why) {
        pages.remove(id);
        // The first reason stands, and the id stays hidden whatever comes later.
        hidden.putIfAbsent(id, why);
        String line = id + ": " + why;
        if (!problems.contains(line)) problems.add(line);
    }
}
