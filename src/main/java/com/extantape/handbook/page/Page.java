package com.extantape.handbook.page;

import java.util.List;

/**
 * One topic. {@code permission} is the page's default permission, or null for none. {@code builtIn} says whether it
 * came from the jar or from the server's own pages folder.
 */
public record Page(String id, Tier tier, String title, String icon, int order, Needs needs, String permission,
                   String when, String unless, List<Section> sections, boolean builtIn) {
    /** The built-in cover page: its text goes around the generated list of topics. */
    public static final String CONTENTS = "contents";

    public Page {
        sections = List.copyOf(sections);
    }

    public boolean admin() {
        return tier == Tier.ADMIN;
    }

    public String layer() {
        return builtIn ? "built-in" : "server";
    }
}
