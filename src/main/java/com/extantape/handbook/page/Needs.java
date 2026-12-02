package com.extantape.handbook.page;

import java.util.List;

/** Plugins that must be enabled and commands that must exist before a page or section can show. */
public record Needs(List<String> plugins, List<String> commands) {
    public static final Needs NONE = new Needs(List.of(), List.of());

    public Needs {
        plugins = List.copyOf(plugins);
        commands = List.copyOf(commands);
    }
}
