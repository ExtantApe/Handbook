package com.extantape.handbook.book;

import com.extantape.handbook.page.Page;
import com.extantape.handbook.page.PageLibrary;
import com.extantape.handbook.render.Topic;
import com.extantape.handbook.visibility.Environment;
import com.extantape.handbook.visibility.Viewer;
import com.extantape.handbook.visibility.Visibility;
import java.util.ArrayList;
import java.util.List;

/**
 * What goes into the book item. Items get dropped, stored in chests and passed to other players, so it holds player
 * pages only, for everyone, admins included. Admin pages are thrown out here before anything is asked about the
 * person, so no permission or config rule can let one in.
 */
public final class ItemSource {
    public record Contents(List<String> intro, List<String> footer, List<Topic> topics) {}

    private ItemSource() {}

    public static Contents of(PageLibrary library, Visibility visibility, Viewer viewer, Environment env) {
        List<Page> playerPages = library.pages().stream().filter(p -> !p.admin()).toList();
        return Collect.contents(playerPages, visibility, viewer, env, true);
    }

    /** The shared step: decide each page for this viewer and keep what passes. */
    public static final class Collect {
        private Collect() {}

        public static Contents contents(List<Page> pages, Visibility visibility, Viewer viewer, Environment env,
                                        boolean itemOnly) {
            List<String> intro = new ArrayList<>();
            List<String> footer = new ArrayList<>();
            List<Topic> topics = new ArrayList<>();
            for (Page page : pages) {
                Visibility.Result result = visibility.decide(page, viewer, env, itemOnly);
                if (!result.shown()) continue;
                if (page.id().equals(Page.CONTENTS)) {
                    // Its section called "footer" goes under the list of topics, and the rest above it.
                    for (Visibility.ShownSection s : result.sections()) {
                        (s.id().equals("footer") ? footer : intro).addAll(s.lines());
                    }
                    continue;
                }
                List<String> lines = result.sections().stream().flatMap(s -> s.lines().stream()).toList();
                topics.add(new Topic(page.id(), page.title(), page.admin(), lines));
            }
            return new Contents(List.copyOf(intro), List.copyOf(footer), List.copyOf(topics));
        }
    }
}
