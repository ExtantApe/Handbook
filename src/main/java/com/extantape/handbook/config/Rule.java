package com.extantape.handbook.config;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One show-or-hide rule for a page or a section. A null field means the rule doesn't mention it. An empty list is
 * kept as written: {@code groups-any: []} and {@code worlds: []} match nothing, so they hide.
 */
public record Rule(Boolean enabled, String permission, List<String> groupsAny, List<String> groupsNone,
                   List<String> worlds, List<String> hideInWorlds, List<String> plugins) {

    static Rule parse(Object value, String what) {
        Map<String, Object> m = StrictYaml.map(value, what);
        StrictYaml.onlyKeys(m, what, "enabled", "permission", "groups-any", "groups-none", "worlds", "hide-in-worlds",
                "plugins");
        return new Rule(
                m.containsKey("enabled") ? StrictYaml.flag(m.get("enabled"), what + ".enabled") : null,
                m.containsKey("permission") ? StrictYaml.text(m.get("permission"), what + ".permission").strip() : null,
                list(m, "groups-any", what, true),
                list(m, "groups-none", what, true),
                list(m, "worlds", what, false),
                list(m, "hide-in-worlds", what, false),
                list(m, "plugins", what, false));
    }

    private static List<String> list(Map<String, Object> m, String key, String what, boolean lowercase) {
        if (!m.containsKey(key)) return null;
        List<String> values = StrictYaml.texts(m.get(key), what + "." + key);
        return lowercase ? values.stream().map(v -> v.toLowerCase(Locale.ROOT)).toList() : values;
    }

    /**
     * Why this rule isn't allowed on an admin page, or null if it only narrows. An admin page can be switched off or
     * limited further; nothing may change who counts as an admin.
     */
    public String widensAdmin(String adminPermission, String pagePermission) {
        if (Boolean.TRUE.equals(enabled)) return "enabled: true isn't allowed on an admin page";
        if (permission != null && !permission.equals(adminPermission) && !permission.equals(pagePermission)) {
            return "permission can't be changed on an admin page";
        }
        if (groupsAny != null && !adminPermission.equals(permission)) {
            return "groups-any on an admin page also needs permission: " + adminPermission;
        }
        return null;
    }
}
