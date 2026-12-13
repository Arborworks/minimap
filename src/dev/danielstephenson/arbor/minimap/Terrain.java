package dev.danielstephenson.arbor.minimap;

/** What the renderer reads: the surface of a column. The game side is an adapter over {@code ClientWorld}; tests use arrays. */
public interface Terrain {
    /** Height value for "not known". */
    int UNKNOWN_HEIGHT = Integer.MIN_VALUE;

    /** Opaque {@code 0xFFRRGGBB} map colour of the column, or 0 when it is not loaded. */
    int color(int x, int z);

    /** The y of the top block, or {@link #UNKNOWN_HEIGHT}. */
    int height(int x, int z);
}
