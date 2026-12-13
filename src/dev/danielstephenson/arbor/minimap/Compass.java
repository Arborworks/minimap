package dev.danielstephenson.arbor.minimap;

/** Pure text helpers: the facing direction and the coordinate readout. */
public final class Compass {
    private static final String[] POINTS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    private Compass() {
    }

    /** The eight-way direction for a game yaw (0 is south, 90 west, 180 north, 270 east; any angle). */
    public static String facing(float yawDegrees) {
        double a = ((yawDegrees + 180.0) % 360.0 + 360.0) % 360.0;
        return POINTS[(int) Math.round(a / 45.0) % 8];
    }

    /** {@code X 123  Y 64  Z -45} with block coordinates (floored, so -0.5 is -1). */
    public static String coords(double x, double y, double z) {
        return "X " + (int) Math.floor(x) + "  Y " + (int) Math.floor(y) + "  Z " + (int) Math.floor(z);
    }
}
