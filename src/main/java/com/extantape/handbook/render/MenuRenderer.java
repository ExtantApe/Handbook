package com.extantape.handbook.render;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

/** The {@code /help} menu in chat: one clickable line for each topic. */
public final class MenuRenderer {
    private MenuRenderer() {}

    public static List<Component> menu(List<Topic> topics) {
        List<Component> out = new ArrayList<>();
        if (topics.isEmpty()) {
            out.add(Component.text("There are no Handbook topics for you here right now.", NamedTextColor.GRAY));
            return out;
        }
        out.add(Component.text("Handbook", NamedTextColor.WHITE).decorate(TextDecoration.BOLD)
                .append(Component.text(" Click a topic to open it.", NamedTextColor.GRAY)
                        .decoration(TextDecoration.BOLD, false)));
        topics.stream().filter(t -> !t.admin()).forEach(t -> out.add(line(t)));
        List<Topic> admin = topics.stream().filter(Topic::admin).toList();
        if (!admin.isEmpty()) {
            out.add(Component.text("Admin pages", NamedTextColor.GRAY));
            admin.forEach(t -> out.add(line(t)));
        }
        out.add(Text.button("All topics as a book", Text.CHAT_CLICK, ClickEvent.runCommand("/help all"),
                "Open the whole Handbook"));
        // The book item holds player pages only, so there's nothing to hand out without one.
        if (topics.stream().anyMatch(t -> !t.admin())) {
            out.add(Text.button("Get your Handbook", Text.CHAT_CLICK, ClickEvent.runCommand("/help book"),
                    "Get the Handbook book, or a fresh copy"));
        }
        return out;
    }

    private static Component line(Topic topic) {
        return Text.button(topic.title(), Text.CHAT_CLICK, ClickEvent.runCommand("/help " + topic.id()),
                "Open " + topic.title());
    }
}
