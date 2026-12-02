package com.extantape.handbook.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * Reads YAML and checks its shape. Everything that isn't exactly what's expected throws {@link Invalid}, so a typo
 * hides something and never shows something. Repeated keys are refused: the later one would silently win.
 */
public final class StrictYaml {
    /** The file or one part of it can't be understood. The message is written for the server's admin. */
    public static final class Invalid extends RuntimeException {
        public Invalid(String message) {
            super(message);
        }
    }

    private StrictYaml() {}

    public static Object load(String text) {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setAllowRecursiveKeys(false);
        options.setMaxAliasesForCollections(10);
        try {
            return new Yaml(new SafeConstructor(options)).load(text);
        } catch (RuntimeException e) {
            String message = String.valueOf(e.getMessage()).strip();
            throw new Invalid("not readable YAML: " + message.replaceAll("\\s+", " "));
        }
    }

    /** A map with text keys. */
    public static Map<String, Object> map(Object value, String what) {
        if (!(value instanceof Map<?, ?> raw)) throw new Invalid(what + " must be a list of settings");
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : raw.entrySet()) {
            if (!(e.getKey() instanceof String key)) throw new Invalid(what + " has a name that isn't text: " + e.getKey());
            out.put(key, e.getValue());
        }
        return out;
    }

    public static void onlyKeys(Map<String, Object> map, String what, String... allowed) {
        List<String> ok = List.of(allowed);
        for (String key : map.keySet()) {
            if (!ok.contains(key)) throw new Invalid(what + " has an unknown setting: " + key);
        }
    }

    public static String text(Object value, String what) {
        if (value instanceof Boolean) {
            throw new Invalid(what + " must be text. YAML reads yes, no, on and off as true or false, so put quotes"
                    + " around the word");
        }
        if (!(value instanceof String s)) throw new Invalid(what + " must be text");
        return s;
    }

    public static boolean flag(Object value, String what) {
        if (!(value instanceof Boolean b)) throw new Invalid(what + " must be true or false");
        return b;
    }

    /** A list of non-blank text. A single value without a list is refused rather than guessed at. */
    public static List<String> texts(Object value, String what) {
        if (!(value instanceof List<?> raw)) throw new Invalid(what + " must be a list");
        List<String> out = new ArrayList<>();
        for (Object item : raw) {
            if (!(item instanceof String s) || s.isBlank()) throw new Invalid(what + " must hold only text");
            out.add(s);
        }
        return List.copyOf(out);
    }
}
