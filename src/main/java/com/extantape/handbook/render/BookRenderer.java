package com.extantape.handbook.render;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * Draws the whole guide as book pages: the contents first, then each topic from the top of a page. The same pages
 * make the on-screen book and the book item; the caller decides which topics go in.
 */
public final class BookRenderer {
    private BookRenderer() {}

    /** @param cover the contents page's own lines: the first group goes above the list, the rest below. */
    public static List<Component> full(List<String> intro, List<String> footer, List<Topic> topics) {
        List<List<Component>> bodies = new ArrayList<>();
        for (Topic topic : topics) bodies.add(body(topic));

        // The contents pages come first, and how many there are doesn't depend on the page numbers in them.
        List<Integer> heights = new ArrayList<>();
        List<Markup.Line> all = new ArrayList<>();
        for (String line : intro) all.add(Markup.parse(line));
        int introCount = all.size();
        for (Topic topic : topics) all.add(new Markup.Line(false, List.of(new Markup.Span("[" + topic.title() + "]", false, null))));
        for (String line : footer) all.add(Markup.parse(line));
        for (Markup.Line line : all) heights.add(BookLayout.height(line));
        // No gaps in the list: a line is spare for the space under the heading and above the footer.
        List<List<Integer>> contents = BookLayout.paginate(heights, BookLayout.LINES - 2, 0);

        int[] start = new int[topics.size()];
        int next = contents.size() + 1;
        for (int i = 0; i < topics.size(); i++) {
            start[i] = next;
            next += bodies.get(i).size();
        }

        List<Component> out = new ArrayList<>();
        for (List<Integer> page : contents) {
            TextComponent.Builder text = Component.text();
            boolean first = true;
            Integer previous = null;
            for (int index : page) {
                if (!first) text.append(Component.newline());
                boolean listStarts = index == introCount && previous != null;
                boolean listEnds = index == introCount + topics.size() && previous != null;
                if (listStarts || listEnds) text.append(Component.newline());
                int topic = index - introCount;
                if (topic >= 0 && topic < topics.size()) {
                    text.append(Text.button(topics.get(topic).title(), Text.BOOK_CLICK,
                            ClickEvent.changePage(start[topic]), "Open " + topics.get(topic).title()));
                } else {
                    text.append(Text.bookLine(all.get(index)));
                }
                first = false;
                previous = index;
            }
            out.add(text.build());
        }
        for (int i = 0; i < topics.size(); i++) {
            for (Component body : bodies.get(i)) {
                TextComponent.Builder nav = Component.text();
                if (i > 0) {
                    nav.append(Text.button("Back", Text.BOOK_CLICK, ClickEvent.changePage(start[i - 1]),
                            "Back to " + topics.get(i - 1).title())).append(Component.space());
                }
                nav.append(Text.button("List", Text.BOOK_CLICK, ClickEvent.changePage(1), "All topics"));
                if (i + 1 < topics.size()) {
                    nav.append(Component.space()).append(Text.button("Next", Text.BOOK_CLICK,
                            ClickEvent.changePage(start[i + 1]), "Next: " + topics.get(i + 1).title()));
                }
                out.add(Component.text().append(body).append(Component.newline()).append(Component.newline())
                        .append(nav.build()).build());
            }
        }
        return out;
    }

    /** One topic on its own, which is what a click in the chat menu opens: books always open at page 1. */
    public static List<Component> single(Topic topic) {
        List<Component> out = new ArrayList<>();
        for (Component body : body(topic)) {
            out.add(Component.text().append(body).append(Component.newline()).append(Component.newline())
                    .append(Text.button("All topics", Text.BOOK_CLICK, ClickEvent.runCommand("/help all"),
                            "Open the whole Handbook"))
                    .build());
        }
        return out;
    }

    /** A topic's title and lines, on as many pages as it needs, leaving room for the buttons underneath. */
    private static List<Component> body(Topic topic) {
        List<Markup.Line> lines = new ArrayList<>();
        lines.add(new Markup.Line(false, List.of(new Markup.Span(topic.title(), true, null))));
        for (String line : topic.lines()) lines.add(Markup.parse(line));
        List<Integer> heights = lines.stream().map(BookLayout::height).toList();
        List<Component> pages = new ArrayList<>();
        for (List<Integer> page : BookLayout.paginate(heights, BookLayout.LINES - 2, 1)) {
            TextComponent.Builder text = Component.text();
            boolean first = true;
            for (int index : page) {
                if (!first) text.append(Component.newline()).append(Component.newline());
                Component line = Text.bookLine(lines.get(index));
                if (index == 0) line = line.decorate(TextDecoration.BOLD);
                text.append(line);
                first = false;
            }
            pages.add(text.build());
        }
        return pages;
    }
}
