package dev.danielstephenson.arbor.minimap;

import java.util.Optional;

/**
 * Decides, every frame, whether the map may be drawn, from what the server's {@code minimap} policy says. Pure: the
 * caller passes the policy and the current tick.
 *
 * <p>The server's answer can come late (it is sent after the join), and a vanilla server never sends one, so an empty
 * policy is ambiguous. The gate therefore holds the map back for {@link #GRACE_TICKS} ticks after each join, so a server
 * that turns the map off is obeyed before the first frame. After that an empty policy means "no policy" and the map is
 * shown. Once a session has seen a policy that turns the map off, an empty policy later in the same session does not
 * turn it back on (the server may have been cut off mid-way): only a new join resets that.
 */
public final class PolicyGate {
    /** Two seconds at 20 ticks per second. */
    public static final long GRACE_TICKS = 40;

    /** What to do this frame. */
    public enum State { WAITING, SHOWN, OFF }

    private long base = Long.MIN_VALUE;
    private boolean sawOff;

    /** A new join, a leave or a server switch: forget the session. */
    public void reset() {
        base = Long.MIN_VALUE;
        sawOff = false;
    }

    public State decide(Optional<String> policy, long tick) {
        if (base == Long.MIN_VALUE || tick < base) {
            base = tick; // first look after a reset, or the tick counter restarted
        }
        if (policy.isPresent()) {
            boolean ok = MinimapPolicy.allowed(policy);
            sawOff = !ok;
            return ok ? State.SHOWN : State.OFF;
        }
        if (sawOff) {
            return State.OFF;
        }
        return tick - base < GRACE_TICKS ? State.WAITING : State.SHOWN;
    }
}
