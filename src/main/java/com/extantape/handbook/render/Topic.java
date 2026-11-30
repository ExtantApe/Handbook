package com.extantape.handbook.render;

import java.util.List;

/** A page one viewer may see, with its facts filled in, ready to draw. */
public record Topic(String id, String title, boolean admin, List<String> lines) {
    public Topic {
        lines = List.copyOf(lines);
    }
}
