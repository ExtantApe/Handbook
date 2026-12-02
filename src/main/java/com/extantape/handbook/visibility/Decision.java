package com.extantape.handbook.visibility;

/** Shown or hidden, and the one thing that decided it. */
public record Decision(boolean shown, String reason) {
    public static Decision show(String reason) {
        return new Decision(true, reason);
    }

    public static Decision hide(String reason) {
        return new Decision(false, reason);
    }

    @Override
    public String toString() {
        return (shown ? "shown: " : "hidden: ") + reason;
    }
}
