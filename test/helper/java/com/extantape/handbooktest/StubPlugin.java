package com.extantape.handbooktest;

import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Stands in for another plugin on a test server: it has that plugin's name and registers the commands listed in
 * stub-commands.txt, and does nothing else. The bot suite builds one jar per stand-in.
 */
public final class StubPlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            try (InputStream in = getResource("stub-commands.txt")) {
                if (in == null) return;
                for (String name : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\s+")) {
                    if (!name.isEmpty()) {
                        event.registrar().register(Commands.literal(name).executes(c -> 1).build(), "stand-in");
                    }
                }
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
    }
}
