package com.extantape.handbook.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extantape.handbook.Fakes;
import com.extantape.handbook.book.ItemSource;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RenderTest {
    @TempDir
    Path folder;

    static String plain(Component c) {
        StringBuilder out = new StringBuilder(c instanceof TextComponent t ? t.content() : "\n");
        c.children().forEach(child -> out.append(plain(child)));
        return out.toString();
    }

    static List<Component> clickable(Component c) {
        List<Component> out = new ArrayList<>();
        if (c.clickEvent() != null) out.add(c);
        c.children().forEach(child -> out.addAll(clickable(child)));
        return out;
    }

    private static List<Topic> topics(int count) {
        return IntStream.range(0, count).mapToObj(i -> new Topic("t" + i, "Topic " + i, false,
                List.of("Words for topic " + i + "."))).toList();
    }

    @Test
    void markupMakesBoldWarningsAndFillInCommands() {
        Markup.Line line = Markup.parse("! Type **[/trust <name>]** now [or not]");
        assertTrue(line.warning());
        assertEquals("! Type [/trust <name>] now [or not]", line.plain());
        Markup.Span command = line.spans().get(1);
        assertTrue(command.bold());
        assertEquals("/trust ", command.suggest());
        assertEquals("/trustlist", Markup.parse("[/trustlist]").spans().getFirst().suggest());
        assertNull(Markup.parse("[Back]").spans().getFirst().suggest());
    }

    @Test
    void everyListButtonOpensItsOwnTopic() {
        List<Topic> topics = topics(30);
        List<Component> pages = BookRenderer.full(List.of("**Your Handbook**", "Click a topic."), List.of("The end."),
                topics);
        int found = 0;
        for (Component page : pages) {
            for (Component button : clickable(page)) {
                String label = plain(button);
                if (!label.startsWith("[Topic ")) continue;
                int target = ((ClickEvent.Payload.Int) button.clickEvent().payload()).integer();
                String title = label.substring(1, label.length() - 1);
                assertTrue(plain(pages.get(target - 1)).startsWith(title + "\n"), label + " opens " + target);
                found++;
            }
        }
        assertEquals(30, found);
    }

    @Test
    void longTopicsRunOnAndStayWithinAPage() {
        String sentence = "This is a fairly long line of made-up help text that has to wrap a few times.";
        Topic topic = new Topic("long", "Long", false, java.util.Collections.nCopies(8, sentence));
        List<Component> pages = BookRenderer.single(topic);
        assertTrue(pages.size() > 1);
        for (Component page : pages) {
            int lines = 0;
            for (String paragraph : plain(page).split("\n", -1)) {
                lines += BookLayout.height(Markup.parse(paragraph));
            }
            assertTrue(lines <= BookLayout.LINES, "a page is " + lines + " lines");
            assertTrue(plain(page).endsWith("[All topics]"));
        }
    }

    @Test
    void menuLinesAreBracketedAndRunHelp() {
        List<Component> menu = MenuRenderer.menu(List.of(new Topic("claims", "Claim your land", false, List.of("x")),
                new Topic("admin-check", "Checking", true, List.of("y"))));
        List<String> commands = menu.stream().flatMap(c -> clickable(c).stream()).map(c -> {
            assertTrue(plain(c).startsWith("[") && plain(c).endsWith("]"));
            assertTrue(c.hoverEvent() != null);
            return ((ClickEvent.Payload.Text) c.clickEvent().payload()).value();
        }).toList();
        assertEquals(List.of("/help claims", "/help admin-check", "/help all", "/help book"), commands);
        assertEquals("[Get your Handbook]", plain(menu.getLast()));
        assertEquals(1, MenuRenderer.menu(List.of()).size());
    }

    /** The book item is the one thing that leaves the admin's hands. */
    @Test
    void theBookItemNeverHoldsAdminTextEvenForAnAdmin() {
        var library = Fakes.library(folder, Map.of("admin-secret.yml",
                "id: admin-secret\ntier: admin\ntitle: Example Secret\norder: 2\n"
                        + "sections:\n  - id: one\n    lines: [\"Secret words\"]\n"));
        var admin = new Fakes.Person().grant("handbook.admin", "lanterngraves.use");
        var item = ItemSource.of(library, Fakes.visibility("pages: {}"), admin, new Fakes.Server());
        String all = String.join("\n", BookRenderer.full(item.intro(), item.footer(), item.topics()).stream()
                .map(RenderTest::plain).toList());
        assertTrue(all.contains("If you die"));
        assertFalse(all.contains("Secret"), all);
        assertFalse(all.contains("handbook why"), all);
        assertTrue(item.topics().stream().noneMatch(Topic::admin));
        // The same admin does see it on screen.
        var screen = ItemSource.Collect.contents(library.pages(), Fakes.visibility("pages: {}"), admin,
                new Fakes.Server(), false);
        assertTrue(screen.topics().stream().anyMatch(t -> t.id().equals("admin-secret")));
    }
}
