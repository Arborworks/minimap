package dev.danielstephenson.arbor.minimap;

/** The zoom levels of the map: how many blocks one map pixel covers. Pure and immutable. */
public final class Zoom {
    private static final int[] LEVELS = {1, 2, 4};
    private final int index;

    private Zoom(int index) {
        this.index = index;
    }

    public static Zoom initial() {
        return new Zoom(0);
    }

    public int blocksPerPixel() {
        return LEVELS[index];
    }

    /** The next level, wrapping from the widest back to the closest. */
    public Zoom next() {
        return new Zoom((index + 1) % LEVELS.length);
    }

    /** Short label, e.g. {@code 1:2} (one pixel is two blocks). */
    public String label() {
        return "1:" + blocksPerPixel();
    }

    /** Blocks from the player to the map's edge for a map {@code size} pixels wide. */
    public int radiusBlocks(int size) {
        return size / 2 * blocksPerPixel();
    }

    @Override public boolean equals(Object o) {
        return o instanceof Zoom z && z.index == index;
    }

    @Override public int hashCode() {
        return index;
    }
}
