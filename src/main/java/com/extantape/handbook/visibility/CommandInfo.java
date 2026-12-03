package com.extantape.handbook.visibility;

import java.util.List;

/**
 * One command on the server, as the More commands list sees it. {@code plugin} is the plugin that added it, in
 * lowercase. {@code labels} is its name and every alias.
 * {@code viewerMay} says whether this viewer may run it. {@code everyPlayerMay} says whether a player with only the
 * default permissions, and no operator status, may run it; when that can't be worked out it must be false.
 */
public record CommandInfo(String plugin, String name, List<String> labels, String description, boolean viewerMay,
                          boolean everyPlayerMay) {
    public CommandInfo {
        labels = List.copyOf(labels);
    }
}
