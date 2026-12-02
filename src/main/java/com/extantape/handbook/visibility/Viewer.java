package com.extantape.handbook.visibility;

import java.util.Locale;

/** Someone a page might be shown to. */
public interface Viewer {
    boolean has(String permission);

    /** Whether the permission was actually given or denied, rather than left to its default. */
    boolean isSet(String permission);

    /** The world they're in. */
    String world();

    /**
     * Group membership, as LuckPerms exposes it. An unset permission defaults to yes for operators, which would put
     * every operator in every group, so a group counts only when its permission was really given.
     */
    default boolean inGroup(String group) {
        String node = "group." + group.toLowerCase(Locale.ROOT);
        return isSet(node) && has(node);
    }
}
