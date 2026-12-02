package com.extantape.handbook.render;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The little bit of formatting a page line can use: {@code **bold**}, {@code [/command <what>]} for a command that
 * fills the chat box when clicked, and a leading {@code "! "} for a warning.
 */
public final class Markup {
    /** A stretch of text. {@code suggest} is what a click puts in the chat box, or null. */
    public record Span(String text, boolean bold, String suggest) {}

    public record Line(boolean warning, List<Span> spans) {
        public String plain() {
            StringBuilder out = new StringBuilder(warning ? "! " : "");
            spans.forEach(s -> out.append(s.text()));
            return out.toString();
        }
    }

    private static final Pattern TOKEN = Pattern.compile("\\*\\*|\\[(/[^\\[\\]]+)]");

    private Markup() {}

    public static Line parse(String raw) {
        boolean warning = raw.startsWith("! ");
        String text = warning ? raw.substring(2) : raw;
        List<Span> spans = new ArrayList<>();
        Matcher m = TOKEN.matcher(text);
        boolean bold = false;
        int from = 0;
        while (m.find()) {
            if (m.start() > from) spans.add(new Span(text.substring(from, m.start()), bold, null));
            if (m.group(1) == null) {
                bold = !bold;
            } else {
                spans.add(new Span("[" + m.group(1) + "]", bold, suggestion(m.group(1))));
            }
            from = m.end();
        }
        if (from < text.length()) spans.add(new Span(text.substring(from), bold, null));
        return new Line(warning, List.copyOf(spans));
    }

    /** Everything before the first {@code <blank>}, ready for the player to finish typing. */
    static String suggestion(String command) {
        int blank = command.indexOf('<');
        return blank < 0 ? command : command.substring(0, blank);
    }
}
