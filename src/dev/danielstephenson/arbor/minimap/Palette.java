package dev.danielstephenson.arbor.minimap;

/** Pure colour helpers on {@code 0xAARRGGBB} ints. */
public final class Palette {
    /** What the map shows where a chunk is not loaded. */
    public static final int UNLOADED = 0xFF14181F;
    public static final int WATER_SHORE = 0xFF6FB6EE;
    public static final int WATER_DEEP = 0xFF1F46A8;

    private Palette() {
    }

    /** Multiplies the red, green and blue by {@code factor} (clamped to 0..255); the alpha is kept. */
    public static int shade(int argb, double factor) {
        return (argb & 0xFF000000) | channel(argb, 16, factor) << 16 | channel(argb, 8, factor) << 8 | channel(argb, 0, factor);
    }

    private static int channel(int argb, int shift, double factor) {
        return clamp((int) Math.round(((argb >> shift) & 0xFF) * factor), 0, 255);
    }

    /** Blends {@code a} towards {@code b} by {@code t} (0..1), all four channels. */
    public static int lerp(int a, int b, double t) {
        double u = Math.max(0, Math.min(1, t));
        int out = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int ca = (a >>> shift) & 0xFF;
            int cb = (b >>> shift) & 0xFF;
            out |= clamp((int) Math.round(ca + (cb - ca) * u), 0, 255) << shift;
        }
        return out;
    }

    /** True for the vanilla water map colour (and near it): blue clearly above red and green. */
    public static boolean isWater(int argb) {
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        return (argb >>> 24) != 0 && b >= 0xC0 && r <= 0x80 && g <= 0x80;
    }

    /** Water colour for a column {@code distance} pixels from the nearest land (0 = shore), fading to deep water by {@code maxDistance}. */
    public static int water(int distance, int maxDistance) {
        return lerp(WATER_SHORE, WATER_DEEP, maxDistance <= 0 ? 1 : (double) distance / maxDistance);
    }

    public static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** WCAG relative luminance of an {@code 0xRRGGBB} colour (alpha ignored). */
    public static double luminance(int rgb) {
        double l = 0;
        double[] w = {0.2126, 0.7152, 0.0722};
        for (int i = 0; i < 3; i++) {
            double c = ((rgb >> (16 - 8 * i)) & 0xFF) / 255.0;
            l += w[i] * (c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4));
        }
        return l;
    }

    /** WCAG contrast ratio (1 to 21) between two opaque colours. */
    public static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** {@code fg} (with its alpha) laid over the opaque {@code bg}; the result is opaque. */
    public static int over(int fg, int bg) {
        return 0xFF000000 | (lerp(0xFF000000 | bg, 0xFF000000 | fg, (fg >>> 24) / 255.0) & 0xFFFFFF);
    }
}
