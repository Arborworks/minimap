package dev.danielstephenson.arbor.minimap;

/**
 * Says when the map pixels must be recomputed. Reading the world costs about two lookups per map pixel, so while the
 * player walks the map is refreshed at most every {@link #MOVE_INTERVAL_MS}, standing still it is refreshed every
 * {@link #IDLE_INTERVAL_MS} (chunks load in), and a change of zoom, size, dimension or a reset redraws at once. Pure.
 */
public final class RedrawGate {
    public static final long MOVE_INTERVAL_MS = 100;
    public static final long IDLE_INTERVAL_MS = 1000;

    private boolean valid;
    private int x;
    private int z;
    private int zoom;
    private int size;
    private String dimension = "";
    private long at;

    /** Forget what was drawn: the next call redraws. */
    public void invalidate() {
        valid = false;
    }

    /** True when the map should be recomputed now; the call records that it was. */
    public boolean shouldRedraw(long nowMs, int px, int pz, int zoomBlocks, int mapSize, String dim) {
        boolean changed = !valid || zoomBlocks != zoom || mapSize != size || !dim.equals(dimension);
        boolean moved = px != x || pz != z;
        boolean redraw = changed
                || (moved && nowMs - at >= MOVE_INTERVAL_MS)
                || nowMs - at >= IDLE_INTERVAL_MS
                || nowMs < at; // the clock went backwards
        if (redraw) {
            valid = true;
            x = px;
            z = pz;
            zoom = zoomBlocks;
            size = mapSize;
            dimension = dim;
            at = nowMs;
        }
        return redraw;
    }
}
