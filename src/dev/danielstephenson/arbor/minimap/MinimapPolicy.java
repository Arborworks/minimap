package dev.danielstephenson.arbor.minimap;

import java.util.Optional;

/**
 * What the server's {@code minimap} policy means for this mod. The convention is {@code surface} (on) or {@code off};
 * no policy at all (vanilla server, older Arbor, nothing set) means on. A value this mod does not know is treated as
 * off, because the server asked for something this map cannot honour.
 */
public final class MinimapPolicy {
    public static final String KEY = "minimap";

    private MinimapPolicy() {
    }

    public static boolean allowed(Optional<String> value) {
        return value.isEmpty() || value.get().equals("surface");
    }

    /** The line shown to the player when the map is hidden, so it does not look like a bug. */
    public static String note(Optional<String> value) {
        return value.isPresent() && !value.get().equals("off")
                ? "minimap hidden: this server asks for \"" + value.get() + "\" which it does not support"
                : "minimap turned off by this server";
    }
}
