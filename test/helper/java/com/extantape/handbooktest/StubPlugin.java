package com.extantape.handbooktest;

import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Stands in for another plugin on a test server: it has that plugin's name and registers the commands listed in
 * stub-commands.txt, a name each, or name=permission for one only that permission may use. It does nothing else.
 * The bot suite builds one jar per stand-in.
 */
public final class StubPlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            try (InputStream in = getResource("stub-commands.txt")) {
                if (in == null) return;
                for (String name : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\s+")) {
                    if (name.isEmpty()) continue;
                    // name=permission makes a command only holders of that permission may use. It isn't
                    // declared, so only operators have it, as with an admin command.
                    String[] parts = name.split("=", 2);
                    var node = Commands.literal(parts[0]).executes(c -> 1);
                    if (parts.length == 2) node.requires(src -> src.getSender().hasPermission(parts[1]));
                    event.registrar().register(node.build(), parts.length == 2 ? "stand-in for admins" : "stand-in");
                }
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
    }
}
