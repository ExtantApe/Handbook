package com.extantape.handbook.book;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extantape.handbook.Fakes;
import com.extantape.handbook.facts.FactNames;
import com.extantape.handbook.page.Page;
import com.extantape.handbook.page.PageLibrary;
import com.extantape.handbook.page.Section;
import com.extantape.handbook.visibility.Visibility;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A kept book travels: to other worlds, into chests and onto lecterns. Review finding: it was built for the world the
 * player was in, so it could promise graves in a world where items drop. Nothing that depends on the world may go in.
 */
class KeptBookTest {
    @TempDir
    Path folder;

    PageLibrary library;
    final Fakes.Server server = new Fakes.Server();
    final Fakes.Person player = new Fakes.Person().grant("lanterngraves.use", "posse.circles");
    final Visibility visibility = Fakes.visibility("pages: {}");

    @BeforeEach
    void load() {
        library = Fakes.library(folder, Map.of());
    }

    private static boolean dependsOnWorld(String fact) {
        return fact != null && FactNames.dependsOnWorld(fact);
    }

    private ItemSource.Contents book() {
        return ItemSource.of(library, visibility, player, server);
    }

    @Test
    void nothingInTheKeptBookDependsOnTheWorld() {
        for (Page page : library.pages()) {
            Visibility.Result result = visibility.decide(page, player, server, true);
            if (!result.shown()) continue;
            assertFalse(dependsOnWorld(page.when()) || dependsOnWorld(page.unless()), page.id());
            for (Visibility.ShownSection shown : result.sections()) {
                Section section = page.sections().stream().filter(s -> s.id().equals(shown.id())).findFirst()
                        .orElseThrow();
                assertFalse(dependsOnWorld(section.when()) || dependsOnWorld(section.unless()),
                        page.id() + "/" + section.id());
            }
        }
    }

    @Test
    void theKeptBookSaysTheSameInEveryWorld() {
        ItemSource.Contents everythingOn = book();
        server.facts.put("lg.graves.here", false);
        server.facts.put("gp.claims.here", false);
        assertEquals(everythingOn, book());
    }

    @Test
    void theKeptBookStillCoversHomesGravesAndClaims() {
        List<String> ids = book().topics().stream().map(t -> t.id()).toList();
        assertTrue(ids.containsAll(List.of("homes", "graves", "claims", "claims-more", "claims-trust")),
                ids.toString());
        String graves = String.join("\n", book().topics().stream().filter(t -> t.id().equals("graves"))
                .flatMap(t -> t.lines().stream()).toList());
        assertTrue(graves.contains("if it falls into the void, it's gone"), graves);
    }

    @Test
    void bookOnlyWordingStaysOffTheScreen() {
        Page graves = library.get("graves");
        assertTrue(graves.sections().stream().anyMatch(Section::bookOnly));
        List<String> onScreen = visibility.decide(graves, player, server, false).sections().stream()
                .map(Visibility.ShownSection::id).toList();
        List<String> inBook = visibility.decide(graves, player, server, true).sections().stream()
                .map(Visibility.ShownSection::id).toList();
        for (Section s : graves.sections()) {
            if (s.bookOnly()) {
                assertFalse(onScreen.contains(s.id()), s.id());
                assertTrue(inBook.contains(s.id()), s.id());
            }
        }
    }
}
