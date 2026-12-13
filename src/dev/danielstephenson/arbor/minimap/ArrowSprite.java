package dev.danielstephenson.arbor.minimap;

/** The player arrow as a small anti-aliased picture, pointing the way the player faces. Pure. */
public final class ArrowSprite {
    public static final int SIZE = 17;
    private static final double[][] SHAPE = {{0, -7}, {5, 6}, {0, 3}, {-5, 6}};
    private static final int FILL = 0xFFFFFFFF;
    private static final int OUTLINE = 0xFF111418;

    private ArrowSprite() {
    }

    /** The screen direction (x right, y down) of a game yaw: 0 is south (down), 90 west (left), 180 north (up). */
    public static double[] direction(float yawDegrees) {
        double a = Math.toRadians(yawDegrees);
        return new double[] {-Math.sin(a), Math.cos(a)};
    }

    /** {@link #SIZE} by {@link #SIZE} pixels; the arrow's centre is the middle pixel. */
    public static int[] render(float yawDegrees) {
        double[] f = direction(yawDegrees);
        double fx = f[0];
        double fy = f[1];
        double rx = -fy;
        double ry = fx; // right-hand side of the facing direction
        double[][] inner = new double[SHAPE.length][2];
        double[][] outer = new double[SHAPE.length][2];
        for (int i = 0; i < SHAPE.length; i++) {
            inner[i] = place(SHAPE[i][0], SHAPE[i][1], fx, fy, rx, ry, 1.0);
            outer[i] = place(SHAPE[i][0], SHAPE[i][1], fx, fy, rx, ry, 1.32);
        }
        int[] px = new int[SIZE * SIZE];
        int mid = SIZE / 2;
        int n = 4;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int in = 0;
                int out = 0;
                for (int sy = 0; sy < n; sy++) {
                    for (int sx = 0; sx < n; sx++) {
                        double qx = x - mid + (sx + 0.5) / n - 0.5;
                        double qy = y - mid + (sy + 0.5) / n - 0.5;
                        if (inside(inner, qx, qy)) {
                            in++;
                        } else if (inside(outer, qx, qy)) {
                            out++;
                        }
                    }
                }
                int total = n * n;
                int alpha = (int) Math.round(255.0 * (in + out) / total);
                if (alpha == 0) {
                    continue;
                }
                int c = Palette.lerp(OUTLINE, FILL, in / (double) (in + out));
                px[y * SIZE + x] = alpha << 24 | (c & 0xFFFFFF);
            }
        }
        return px;
    }

    private static double[] place(double lx, double ly, double fx, double fy, double rx, double ry, double grow) {
        // local +y is backwards, local -y forwards; local +x is to the right
        double gx = lx * grow;
        double gy = ly * grow;
        return new double[] {rx * gx - fx * gy, ry * gx - fy * gy};
    }

    private static boolean inside(double[][] poly, double x, double y) {
        boolean in = false;
        for (int i = 0, j = poly.length - 1; i < poly.length; j = i++) {
            double xi = poly[i][0];
            double yi = poly[i][1];
            double xj = poly[j][0];
            double yj = poly[j][1];
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) {
                in = !in;
            }
        }
        return in;
    }
}
