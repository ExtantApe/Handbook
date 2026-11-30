package com.extantape.handbook.visibility;

/** What's true on the server right now, for one viewer. Any method may throw; the caller hides what asked. */
public interface Environment {
    boolean pluginEnabled(String name);

    boolean commandPresent(String name);

    /** A live fact: a String to put in text, a Boolean for {@code when} and {@code unless}, or null if unknown. */
    Object fact(String name);
}
