package com.extantape.handbook.render;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits text into book pages. The client never tells the server how text wraps, so this estimates with the default
 * font's widths and leaves a line spare.
 */
public final class BookLayout {
    /** A page is 114 pixels wide and 14 lines tall. */
    static final int WIDTH = 114;
    static final int LINES = 14;

    private BookLayout() {}

    static int width(char c, boolean bold) {
        int w = switch (c) {
            case 'i', '!', ',', '.', ':', ';', '|', '\'' -> 2;
            case 'l', '`' -> 3;
            case ' ', 't', 'I', '[', ']' -> 4;
            case 'f', 'k', '<', '>', '(', ')', '"', '*', '{', '}' -> 5;
            case '@', '~' -> 7;
            default -> c < 128 ? 6 : 9;
        };
        return bold ? w + 1 : w;
    }

    /** How many lines a paragraph takes once the client wraps it at spaces. */
    static int height(Markup.Line line) {
        int lines = 1;
        int used = 0;
        int word = 0;
        List<Markup.Span> spans = new ArrayList<>(line.spans());
        if (line.warning()) spans.add(0, new Markup.Span("! ", false, null));
        for (Markup.Span span : spans) {
            for (char c : span.text().toCharArray()) {
                int w = width(c, span.bold());
                if (c == ' ') {
                    used += word + w;
                    word = 0;
                } else {
                    word += w;
                    if (used + word > WIDTH) {
                        lines++;
                        if (used > 0) {
                            used = 0;
                        } else {
                            word = w; // One word wider than the page breaks in the middle.
                        }
                    }
                }
            }
        }
        return lines;
    }

    /**
     * Fills pages with blocks, never splitting one. Each block is what has to stay together, with the number of
     * lines it takes. A blank line goes between blocks that share a page.
     *
     * @param room lines a page has for blocks, after any heading or buttons
     * @return for each page, the indexes of its blocks
     */
    static List<List<Integer>> paginate(List<Integer> heights, int room, int gap) {
        List<List<Integer>> pages = new ArrayList<>();
        List<Integer> page = new ArrayList<>();
        int used = 0;
        for (int i = 0; i < heights.size(); i++) {
            int need = heights.get(i) + (page.isEmpty() ? 0 : gap);
            if (!page.isEmpty() && used + need > room) {
                pages.add(page);
                page = new ArrayList<>();
                used = 0;
                need = heights.get(i);
            }
            page.add(i);
            used += need;
        }
        if (!page.isEmpty() || pages.isEmpty()) pages.add(page);
        return pages;
    }
}
