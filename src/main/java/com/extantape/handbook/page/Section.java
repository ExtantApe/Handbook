package com.extantape.handbook.page;

import java.util.List;

/**
 * Part of a page, so a server can hide just that part. {@code when} and {@code unless} name a yes-or-no fact; both
 * hide the section when the fact can't be read. A {@code bookOnly} section is for the kept book and never shows on
 * screen: it's where a page says something true in every world, in place of what it says about this one. A
 * {@code commandList} section puts the commands every player may use after its lines, on screen only.
 */
public record Section(String id, List<String> lines, Needs needs, String when, String unless, boolean bookOnly,
                      boolean commandList) {
    public Section {
        lines = List.copyOf(lines);
    }
}
