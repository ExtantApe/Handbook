package com.extantape.handbook;

import com.extantape.handbook.config.HandbookConfig;
import com.extantape.handbook.page.PageLibrary;
import com.extantape.handbook.visibility.CommandInfo;
import com.extantape.handbook.visibility.Environment;
import com.extantape.handbook.visibility.Viewer;
import com.extantape.handbook.visibility.Visibility;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** Made-up players and a made-up server for the tests. */
public final class Fakes {
    private Fakes() {}

    /** Permissions that were really given. With {@code op}, anything never set answers yes, as the game does. */
    public static final class Person implements Viewer {
        private final Set<String> granted = new HashSet<>();
        private final Set<String> denied = new HashSet<>();
        public boolean op;
        public String world = "example_world";
        public Predicate<String> throwsOn = p -> false;

        public Person grant(String... permissions) {
            granted.addAll(List.of(permissions));
            return this;
        }

        public Person deny(String... permissions) {
            denied.addAll(List.of(permissions));
            return this;
        }

        @Override
        public boolean has(String permission) {
            if (throwsOn.test(permission)) throw new IllegalStateException("broken check");
            if (granted.contains(permission)) return true;
            if (denied.contains(permission)) return false;
            // Handbook's own permissions are declared default: false, so operators don't get them.
            return op && !permission.startsWith("handbook.");
        }

        @Override
        public boolean isSet(String permission) {
            if (throwsOn.test(permission)) throw new IllegalStateException("broken check");
            return granted.contains(permission) || denied.contains(permission);
        }

        @Override
        public String world() {
            return world;
        }
    }

    /** Every plugin and command is there unless listed as missing. */
    public static final class Server implements Environment {
        public final Set<String> missingPlugins = new HashSet<>();
        public final Set<String> missingCommands = new HashSet<>();
        public final Map<String, Object> facts = new HashMap<>(Map.of(
                "gp.tool.claim", "golden shovel", "gp.tool.inspect", "stick", "gp.blocks.initial", "100",
                "gp.blocks.perhour", "100", "gp.blocks.max", "10,000", "gp.blocks.remaining", "250",
                "gp.claims.here", true, "lg.graves.here", true));
        public final Set<String> brokenFacts = new HashSet<>();
        /** What the More commands list reads. Empty unless a test adds some. */
        public final List<CommandInfo> commands = new ArrayList<>();
        public boolean commandsThrow;

        @Override
        public boolean pluginEnabled(String name) {
            return !missingPlugins.contains(name);
        }

        @Override
        public boolean commandPresent(String name) {
            return !missingCommands.contains(name);
        }

        @Override
        public Object fact(String name) {
            if (brokenFacts.contains(name)) throw new IllegalStateException("broken fact");
            return facts.get(name);
        }

        @Override
        public List<CommandInfo> commands() {
            if (commandsThrow) throw new IllegalStateException("broken command map");
            return commands;
        }
    }

    public static String page(String id, String tier, String extra) {
        return "id: " + id + "\ntier: " + tier + "\ntitle: Example " + id + "\norder: 500\n" + extra
                + "sections:\n  - id: one\n    lines: [\"Line of " + id + "\"]\n";
    }

    /** The built-in pages plus these server files (name to text). */
    public static PageLibrary library(Path folder, Map<String, String> files) {
        try {
            Path pages = Files.createDirectories(folder.resolve("pages"));
            for (Map.Entry<String, String> f : files.entrySet()) {
                Files.writeString(pages.resolve(f.getKey()), f.getValue());
            }
            return PageLibrary.load(pages);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    public static Visibility visibility(String config, List<String> failures) {
        return new Visibility(HandbookConfig.parse(config), (key, error) -> failures.add(key));
    }

    public static Visibility visibility(String config) {
        return visibility(config, new ArrayList<>());
    }
}
