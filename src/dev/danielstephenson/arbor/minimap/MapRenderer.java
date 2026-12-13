package dev.danielstephenson.arbor.minimap;

/**
 * Turns a {@link Terrain} into the pixels of a round map. Pure: no game types, no drawing. North is up (-z),
 * east is right (+x); one pixel is {@code blocksPerPixel} blocks. Land is shaded by the slope towards the
 * north-west light (a heightmap relief) and slightly by height above the player; water fades from a light shore
 * to deep blue by its distance (in pixels) from land; unloaded columns are dark; a ring frames the disc.
 */
public final class MapRenderer {
    /** Water pixels farther than this from land (in pixels) are fully deep. */
    static final int WATER_FADE = 8;
    static final int RING = 3;

    private MapRenderer() {
    }

    /**
     * Renders {@code size * size} pixels into {@code out} (row by row, top-left first).
     *
     * @param playerY the player's block y, used for the gentle height tint
     * @return how many map columns were loaded
     */
    public static int render(Terrain t, int centerX, int centerZ, int playerY, int size, int blocksPerPixel, int[] out) {
        int w = size + 2;
        int[] col = new int[w * w];
        int[] hgt = new int[w * w];
        int half = size / 2;
        int loaded = 0;
        for (int j = -1; j <= size; j++) {
            for (int i = -1; i <= size; i++) {
                int bx = centerX + (i - half) * blocksPerPixel;
                int bz = centerZ + (j - half) * blocksPerPixel;
                int k = (j + 1) * w + i + 1;
                col[k] = t.color(bx, bz);
                hgt[k] = col[k] == 0 ? Terrain.UNKNOWN_HEIGHT : t.height(bx, bz);
                if (i >= 0 && j >= 0 && i < size && j < size && col[k] != 0) {
                    loaded++;
                }
            }
        }
        double r = size / 2.0;
        double mid = (size - 1) / 2.0;
        for (int j = 0; j < size; j++) {
            for (int i = 0; i < size; i++) {
                double d = Math.hypot(i - mid, j - mid);
                int k = (j + 1) * w + i + 1;
                int px;
                if (d > r + 0.5) {
                    px = 0;
                } else if (d >= r - RING) {
                    px = ring(d, r);
                } else {
                    px = terrain(col, hgt, w, i + 1, j + 1, playerY, blocksPerPixel);
                    px = Palette.shade(px, 1 - 0.22 * Math.pow(d / r, 3));
                }
                out[j * size + i] = px;
            }
        }
        return loaded;
    }

    private static int ring(double d, double r) {
        double outerEdge = Math.min(1, r + 0.5 - d);
        int base = d >= r - 1.5 ? 0x0B0E12 : 0xC9D6E2; // dark outside, a light inner edge
        int alpha = (int) Math.round(255 * outerEdge);
        return alpha << 24 | base;
    }

    private static int terrain(int[] col, int[] hgt, int w, int x, int z, int playerY, int bpp) {
        int k = z * w + x;
        int c = col[k];
        if (c == 0) {
            return Palette.UNLOADED;
        }
        if (Palette.isWater(c)) {
            int dist = landDistance(col, w, x, z);
            int base = Palette.water(dist, WATER_FADE);
            return (x * 7 + z * 13) % 11 == 0 ? Palette.shade(base, 1.12) : base;
        }
        double f = 1;
        int h = hgt[k];
        if (h != Terrain.UNKNOWN_HEIGHT) {
            int e = known(hgt, k + 1, h);
            int s = known(hgt, k + w, h);
            int ww = known(hgt, k - 1, h);
            int n = known(hgt, k - w, h);
            double slope = ((e + s) - (ww + n)) / (double) bpp;
            f += Palette.clamp((int) Math.round(slope * 100), -40, 35) / 100.0 * 0.9;
            f += Math.max(-0.12, Math.min(0.15, (h - playerY) / 64.0 * 0.1));
        }
        return Palette.shade(c, f);
    }

    /** A neighbour's height, or the column's own when the neighbour's is not known (so the edge is flat). */
    private static int known(int[] hgt, int k, int own) {
        return hgt[k] == Terrain.UNKNOWN_HEIGHT ? own : hgt[k];
    }

    /** Pixels to the nearest non-water loaded column within {@link #WATER_FADE} (Chebyshev), else {@link #WATER_FADE}. */
    private static int landDistance(int[] col, int w, int x, int z) {
        int rows = col.length / w;
        for (int d = 1; d <= WATER_FADE; d++) {
            for (int dz = -d; dz <= d; dz++) {
                for (int dx = -d; dx <= d; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != d) {
                        continue;
                    }
                    int xx = x + dx;
                    int zz = z + dz;
                    if (xx < 0 || zz < 0 || xx >= w || zz >= rows) {
                        continue;
                    }
                    int c = col[zz * w + xx];
                    if (c != 0 && !Palette.isWater(c)) {
                        return d - 1;
                    }
                }
            }
        }
        return WATER_FADE;
    }
}
