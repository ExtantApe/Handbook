package com.extantape.handbook.facts;

import java.util.Set;
import java.util.regex.Pattern;

/** The facts a page can use. */
public final class FactNames {
    public static final Pattern PLACEHOLDER = Pattern.compile("\\{([a-z][a-z0-9.]*)}");

    /** Facts that fill text, written {@code {name}}. */
    public static final Set<String> TEXT = Set.of("gp.tool.claim", "gp.tool.inspect", "gp.blocks.initial",
            "gp.blocks.perhour", "gp.blocks.max", "gp.blocks.remaining");
    /** Yes-or-no facts, for {@code when:} and {@code unless:}. */
    public static final Set<String> YES_NO = Set.of("gp.claims.here", "lg.graves.here");

    private FactNames() {}

    /** Facts that move while you play. A kept book would show an old number, so it leaves them out. */
    public static boolean changesOften(String name) {
        return name.equals("gp.blocks.remaining");
    }

    /**
     * Facts that differ from world to world. A kept book goes to other worlds and into chests, so anything that
     * depends on one of these stays out of it.
     */
    public static boolean dependsOnWorld(String name) {
        return name.equals("gp.claims.here") || name.equals("lg.graves.here");
    }

    /** Why a yes-or-no fact hid something, in plain words. */
    public static String describe(String name, boolean value) {
        return switch (name) {
            case "gp.claims.here" -> value ? "claims are on in this world" : "claims are off in this world";
            case "lg.graves.here" -> value ? "graves are on in this world" : "graves are off in this world";
            default -> name + " is " + value;
        };
    }
}
