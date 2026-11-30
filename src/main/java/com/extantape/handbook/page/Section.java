package com.extantape.handbook.page;

import java.util.List;

/**
 * Part of a page, so a server can hide just that part. {@code when} and {@code unless} name a yes-or-no fact; both
 * hide the section when the fact can't be read.
 */
public record Section(String id, List<String> lines, Needs needs, String when, String unless) {
    public Section {
        lines = List.copyOf(lines);
    }
}
