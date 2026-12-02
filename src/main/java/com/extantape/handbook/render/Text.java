package com.extantape.handbook.render;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * Colors and buttons. Chat is read on a dark background and uses aqua and gold. A book's paper is light, where those
 * can't be read, so books use dark blue and dark red. Every button has brackets and hover text, so it reads the same
 * without color.
 */
public final class Text {
    public static final TextColor CHAT_CLICK = NamedTextColor.AQUA;
    public static final TextColor CHAT_WARN = NamedTextColor.GOLD;
    public static final TextColor BOOK_CLICK = NamedTextColor.DARK_BLUE;
    public static final TextColor BOOK_WARN = NamedTextColor.DARK_RED;

    private Text() {}

    public static Component button(String label, TextColor color, ClickEvent click, String hover) {
        return Component.text("[" + label + "]", color).clickEvent(click)
                .hoverEvent(HoverEvent.showText(Component.text(hover)));
    }

    /** A page line as it looks in a book. */
    public static Component bookLine(Markup.Line line) {
        TextComponent.Builder out = Component.text();
        if (line.warning()) out.append(Component.text("! ", BOOK_WARN));
        for (Markup.Span span : line.spans()) {
            Component part = Component.text(span.text());
            if (span.bold()) part = part.decorate(TextDecoration.BOLD);
            if (span.suggest() != null) {
                part = part.color(BOOK_CLICK).clickEvent(ClickEvent.suggestCommand(span.suggest()))
                        .hoverEvent(HoverEvent.showText(Component.text("Put " + span.suggest().strip() + " in chat")));
            } else if (line.warning()) {
                part = part.color(BOOK_WARN);
            }
            out.append(part);
        }
        return out.build();
    }

    /** A page line as plain text, for the console. */
    public static String consoleLine(String raw) {
        return Markup.parse(raw).plain();
    }
}
