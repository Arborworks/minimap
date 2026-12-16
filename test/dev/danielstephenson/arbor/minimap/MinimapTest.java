package dev.danielstephenson.arbor.minimap;

import java.util.Optional;

/** The minimap mod's pure logic: colour and shading, the renderer, the arrow, zoom, policy, compass (no game). */
public final class MinimapTest {
    private static int checks;

    public static void main(String[] args) {
        colours();
        renderer();
        arrow();
        zoom();
        policy();
        compass();
        policyGate();
        redrawGate();
        layout();
        readability();
        System.out.println("MinimapTest: PASS (" + checks + " checks)");
    }

    private static void ok(boolean cond, String what) {
        checks++;
        if (!cond) {
            throw new AssertionError(what);
        }
    }

    private static boolean blue(int c) { return b(c) > g(c) && b(c) > r(c); }

    private static int r(int c) { return (c >> 16) & 0xFF; }

    private static int g(int c) { return (c >> 8) & 0xFF; }

    private static int b(int c) { return c & 0xFF; }

    private static void colours() {
        ok(Palette.shade(0xFF808080, 1.0) == 0xFF808080, "shade 1 is identity");
        ok(Palette.shade(0xFF808080, 0.5) == 0xFF404040, "shade halves");
        ok(Palette.shade(0xFFF0F0F0, 2.0) == 0xFFFFFFFF, "shade clamps high");
        ok(Palette.shade(0xFF102030, -1) == 0xFF000000, "shade clamps low");
        ok(Palette.shade(0x80FF0000, 0.5) >>> 24 == 0x80, "shade keeps alpha");
        ok(Palette.lerp(0xFF000000, 0xFFFFFFFF, 0.5) == 0xFF808080, "lerp midpoint");
        ok(Palette.lerp(0xFF102030, 0xFF405060, 0) == 0xFF102030 && Palette.lerp(0xFF102030, 0xFF405060, 1) == 0xFF405060, "lerp ends");
        ok(Palette.lerp(0xFF000000, 0xFFFFFFFF, 7) == 0xFFFFFFFF, "lerp clamps t");
        ok(Palette.isWater(0xFF4040FF), "vanilla water colour is water");
        ok(!Palette.isWater(0xFF7FB238) && !Palette.isWater(0xFFA0A0FF) && !Palette.isWater(0), "grass, ice and nothing are not water");
        ok(Palette.water(0, 8) == Palette.WATER_SHORE && Palette.water(8, 8) == Palette.WATER_DEEP && Palette.water(99, 8) == Palette.WATER_DEEP,
                "water goes shore to deep");
        int mid = Palette.water(4, 8);
        ok(b(mid) < b(Palette.WATER_SHORE) && b(mid) > b(Palette.WATER_DEEP), "water darkens with distance");
    }

    /** A terrain from a function; color 0 where {@code loaded} says no. */
    private interface Fn { int at(int x, int z); }

    private static Terrain terrain(Fn color, Fn height) {
        return new Terrain() {
            @Override public int color(int x, int z) { return color.at(x, z); }

            @Override public int height(int x, int z) { return height.at(x, z); }
        };
    }

    private static final int GRASS = 0xFF7FB238;
    private static final int WATER = 0xFF4040FF;

    private static void renderer() {
        int size = 64;
        int[] out = new int[size * size];
        // flat grass: every disc pixel the same colour family, corners see-through, ring at the edge
        int loaded = MapRenderer.render(terrain((x, z) -> GRASS, (x, z) -> 64), 0, 0, 64, size, 1, out);
        ok(loaded == size * size, "all columns counted as loaded");
        ok(out[0] == 0 && out[size - 1] == 0 && out[size * size - 1] == 0, "corners outside the disc are transparent");
        ok(out[(size / 2) * size + size - 1] >>> 24 >= 0xF0 && b(out[(size / 2) * size + size - 1]) < 0x30, "the ring is dark and opaque");
        int centre = out[(size / 2) * size + size / 2];
        ok(centre == GRASS, "flat terrain keeps its map colour at the centre: " + Integer.toHexString(centre));
        // a slope rising to the south-east is lit (north-west light); one rising to the north-west is in shadow
        int[] lit = new int[size * size];
        MapRenderer.render(terrain((x, z) -> GRASS, (x, z) -> 64 + (x + z)), 0, 0, 64, size, 1, lit);
        int[] dark = new int[size * size];
        MapRenderer.render(terrain((x, z) -> GRASS, (x, z) -> 64 - (x + z)), 0, 0, 64, size, 1, dark);
        int c = (size / 2) * size + size / 2;
        ok(g(lit[c]) > g(centre) && g(dark[c]) < g(centre), "slope brightens one side and darkens the other");
        // unknown heights: no shading, no crash
        int[] noh = new int[size * size];
        MapRenderer.render(terrain((x, z) -> GRASS, (x, z) -> Terrain.UNKNOWN_HEIGHT), 0, 0, 64, size, 1, noh);
        ok(noh[c] == GRASS, "unknown heights give flat colour");
        // higher than the player is a touch brighter
        int[] high = new int[size * size];
        MapRenderer.render(terrain((x, z) -> GRASS, (x, z) -> 200), 0, 0, 64, size, 1, high);
        ok(g(high[c]) > g(centre), "ground above the player is brighter");
        // not loaded: dark fog, and the loaded count reflects it
        int[] half = new int[size * size];
        int n = MapRenderer.render(terrain((x, z) -> x < 0 ? 0 : GRASS, (x, z) -> 64), 0, 0, 64, size, 1, half);
        ok(n > 0 && n < size * size, "half loaded counted");
        ok(half[c - 10] == Palette.shade(Palette.UNLOADED, 1 - 0.22 * Math.pow(10 / 32.0, 3)) || r(half[c - 10]) < 0x30, "unloaded columns are dark");
        // water: pixels near land are lighter than far from land; land stays grass-like
        int[] sea = new int[size * size];
        MapRenderer.render(terrain((x, z) -> x < 0 ? WATER : GRASS, (x, z) -> 63), 0, 0, 64, size, 1, sea);
        int row = (size / 2) * size;
        int nearShore = sea[row + size / 2 - 1];
        int farWater = sea[row + size / 2 - 20];
        ok(b(nearShore) > b(farWater) || g(nearShore) > g(farWater), "water is lighter at the shore than far out");
        ok(b(farWater) > r(farWater) && b(farWater) > g(farWater), "water reads blue");
        ok(g(sea[row + size / 2 + 6]) > b(sea[row + size / 2 + 6]), "land beside the water is still land coloured");
        // zoom: one pixel covers more blocks, so a 1-block-wide stripe vanishes between samples at 1:4 but shows at 1:1
        int[] z1 = new int[size * size];
        MapRenderer.render(terrain((x, z) -> x == 0 ? WATER : GRASS, (x, z) -> 64), 0, 0, 64, size, 1, z1);
        ok(blue(z1[c]), "the stripe at the centre column shows at 1:1");
        // the centre pixel is the player's own column (the arrow sits on it)
        int[] who = new int[size * size];
        MapRenderer.render(terrain((x, z) -> x == 5 && z == -7 ? WATER : GRASS, (x, z) -> 64), 5, -7, 64, size, 1, who);
        ok(blue(who[c]), "the map is centred on the given block");
    }

    private static void arrow() {
        int s = ArrowSprite.SIZE;
        int mid = s / 2;
        double[] south = ArrowSprite.direction(0);
        double[] west = ArrowSprite.direction(90);
        double[] north = ArrowSprite.direction(180);
        double[] east = ArrowSprite.direction(270);
        ok(Math.abs(south[1] - 1) < 1e-9 && Math.abs(north[1] + 1) < 1e-9, "yaw 0 points down, 180 up");
        ok(Math.abs(west[0] + 1) < 1e-9 && Math.abs(east[0] - 1) < 1e-9, "yaw 90 points left, 270 right");
        // the tip pixel: facing north the top of the sprite is filled and the bottom row tip is not
        int[] n = ArrowSprite.render(180);
        ok(n[1 * s + mid] >>> 24 != 0, "north arrow reaches the top");
        ok(n[(s - 1) * s + mid] >>> 24 == 0, "north arrow does not reach the bottom centre");
        int[] sArrow = ArrowSprite.render(0);
        ok(sArrow[(s - 2) * s + mid] >>> 24 != 0 && sArrow[mid] >>> 24 == 0, "south arrow points down");
        int[] e = ArrowSprite.render(270);
        ok(e[mid * s + s - 2] >>> 24 != 0 && e[mid * s + 0] >>> 24 == 0, "east arrow points right");
        ok(n[mid * s + mid] >>> 24 == 0xFF && (n[mid * s + mid] & 0xFFFFFF) > 0xE0E0E0, "the arrow's centre is a solid light fill");
        boolean outline = false;
        for (int px : n) {
            int a = px >>> 24;
            outline |= a == 0xFF && (px & 0xFFFFFF) < 0x303030;
        }
        ok(outline, "the arrow has a dark outline");
        ok(java.util.Arrays.equals(ArrowSprite.render(90), ArrowSprite.render(90)), "rendering is deterministic");
    }

    private static void zoom() {
        Zoom z = Zoom.initial();
        ok(z.blocksPerPixel() == 1 && z.label().equals("1:1"), "starts at 1:1");
        Zoom z2 = z.next();
        Zoom z3 = z2.next();
        ok(z2.blocksPerPixel() == 2 && z3.blocksPerPixel() == 4, "levels 2 then 4");
        ok(z3.next().equals(z) && z3.next().blocksPerPixel() == 1, "wraps to the closest");
        ok(z.blocksPerPixel() == 1, "zoom is immutable");
        ok(z3.radiusBlocks(80) == 160 && z.radiusBlocks(80) == 40, "radius in blocks follows the zoom");
        ok(z3.radiusBlocks(128) <= 256, "the widest map stays inside ClientWorld.MAX_RANGE");
    }

    private static void policy() {
        ok(MinimapPolicy.allowed(Optional.empty()), "no policy: allowed");
        ok(MinimapPolicy.allowed(Optional.of("surface")), "surface: allowed");
        ok(!MinimapPolicy.allowed(Optional.of("off")), "off: hidden");
        ok(!MinimapPolicy.allowed(Optional.of("cave")), "a level this map does not have: hidden");
        ok(MinimapPolicy.note(Optional.of("off")).contains("turned off by this server"), "note says the server turned it off");
        ok(MinimapPolicy.note(Optional.of("cave")).contains("cave"), "note names an unknown level");
        ok(MinimapPolicy.KEY.equals("minimap"), "policy key");
    }

    private static void compass() {
        ok(Compass.facing(180).equals("N") && Compass.facing(-180).equals("N") && Compass.facing(540).equals("N"), "north");
        ok(Compass.facing(0).equals("S") && Compass.facing(90).equals("W") && Compass.facing(270).equals("E") && Compass.facing(-90).equals("E"), "S, W, E");
        ok(Compass.facing(225).equals("NE") && Compass.facing(135).equals("NW") && Compass.facing(45).equals("SW") && Compass.facing(315).equals("SE"), "diagonals");
        ok(Compass.facing(200).equals("N") && Compass.facing(210).equals("NE"), "rounds to the nearest point");
        ok(Compass.coords(12.9, 64.0, -0.5).equals("X 12  Y 64  Z -1"), "coords floor");
    }

    private static void policyGate() {
        PolicyGate g = new PolicyGate();
        Optional<String> none = Optional.empty();
        ok(g.decide(none, 100) == PolicyGate.State.WAITING, "no answer yet: held back at the join");
        ok(g.decide(none, 100 + PolicyGate.GRACE_TICKS - 1) == PolicyGate.State.WAITING, "still held just before the grace ends");
        ok(g.decide(none, 100 + PolicyGate.GRACE_TICKS) == PolicyGate.State.SHOWN, "a server that never answers: shown after the grace");
        ok(g.decide(Optional.of("off"), 300) == PolicyGate.State.OFF, "a late off is obeyed at once");
        ok(g.decide(none, 400) == PolicyGate.State.OFF, "the policy vanishing mid-session does not turn the map back on");
        ok(g.decide(Optional.of("surface"), 401) == PolicyGate.State.SHOWN, "an explicit surface turns it on again");
        g.reset();
        ok(g.decide(Optional.of("off"), 1) == PolicyGate.State.OFF, "off is obeyed on the very first frame");
        g.reset();
        ok(g.decide(none, 1) == PolicyGate.State.WAITING, "a reset (server switch) holds the map back again");
        ok(g.decide(Optional.of("nonsense"), 2) == PolicyGate.State.OFF, "an unknown level is off");
        g.reset();
        g.decide(none, 5000);
        ok(g.decide(none, 10) == PolicyGate.State.WAITING, "a restarted tick counter restarts the grace");
    }

    private static void redrawGate() {
        RedrawGate r = new RedrawGate();
        ok(r.shouldRedraw(0, 0, 0, 1, 80, "o"), "first call draws");
        ok(!r.shouldRedraw(10, 0, 0, 1, 80, "o"), "standing still shortly after: no redraw");
        ok(!r.shouldRedraw(50, 1, 0, 1, 80, "o"), "moving within the move interval: no redraw");
        ok(r.shouldRedraw(100, 1, 0, 1, 80, "o"), "moving after the interval: redraw");
        ok(!r.shouldRedraw(500, 1, 0, 1, 80, "o"), "standing still: no redraw");
        ok(r.shouldRedraw(100 + RedrawGate.IDLE_INTERVAL_MS, 1, 0, 1, 80, "o"), "idle refresh once a second");
        long t = 5000;
        r.shouldRedraw(t + 1, 1, 0, 1, 80, "o");
        ok(r.shouldRedraw(t + 2, 1, 0, 2, 80, "o"), "zoom change redraws at once");
        ok(r.shouldRedraw(t + 3, 1, 0, 2, 64, "o"), "size change redraws at once");
        ok(r.shouldRedraw(t + 4, 1, 0, 2, 64, "minecraft:the_end"), "dimension change redraws at once");
        r.invalidate();
        ok(r.shouldRedraw(t + 5, 1, 0, 2, 64, "minecraft:the_end"), "invalidate redraws");
        ok(r.shouldRedraw(t - 1000, 1, 0, 2, 64, "minecraft:the_end"), "a backwards clock redraws");
        // a walk of 10 seconds at 60 fps, a block per frame, costs at most 100 redraws, not 600
        RedrawGate w = new RedrawGate();
        int n = 0;
        for (int f = 0; f < 600; f++) {
            n += w.shouldRedraw(f * 1000L / 60, f, 0, 1, 80, "o") ? 1 : 0;
        }
        ok(n <= 101, "travelling redraws about ten times a second, not every frame: " + n);
    }

    private static void layout() {
        var tl = dev.danielstephenson.arbor.api.HudCanvas.Anchor.TOP_LEFT;
        var bl = dev.danielstephenson.arbor.api.HudCanvas.Anchor.BOTTOM_LEFT;
        var br = dev.danielstephenson.arbor.api.HudCanvas.Anchor.BOTTOM_RIGHT;
        var tr = dev.danielstephenson.arbor.api.HudCanvas.Anchor.TOP_RIGHT;
        ok(Layout.fit(tl, 640, 360, 128, 6, 9) == 128, "a roomy screen keeps the wanted size");
        ok(Layout.fit(tl, 480, 120, 128, 6, 9) < 128 && Layout.fit(tl, 480, 120, 128, 6, 9) >= Layout.MIN_SIZE, "a short screen shrinks the map");
        int s = Layout.fit(tl, 480, 150, 128, 6, 9);
        ok(s + Layout.LABEL + Layout.footer(9) + 12 <= 150 || s == Layout.MIN_SIZE, "the whole map block fits the screen height");
        ok(Layout.fit(tl, 100, 100, 128, 6, 9) == Layout.MIN_SIZE, "a tiny screen still gets the smallest map, not none");
        ok(Layout.fit(br, 420, 300, 128, 6, 9) < 128, "bottom corners keep clear of the hotbar on a narrow screen");
        ok(Layout.fit(tl, 640, 360, 127, 6, 9) % 2 == 0, "sizes are even");
        ok(Layout.reservedY(bl) > 0 && Layout.reservedY(tr) > 0 && Layout.reservedY(tl) == 0 && Layout.reservedY(br) == 0,
                "chat and effect icons reserve room, free corners do not");
        ok(Layout.fit(bl, 640, 270, 128, 6, 9) < 128, "bottom-left leaves room for the chat");
        ok(!Dimensions.hasSurface("minecraft:the_nether") && Dimensions.hasSurface("minecraft:overworld")
                && Dimensions.hasSurface("minecraft:the_end") && Dimensions.hasSurface("pack:custom"), "only the nether has no surface");
    }

    private static void readability() {
        int backing = MinimapMod.BACKING;
        for (int terrain : new int[] {0xFFFFFFFF, 0xFFF7F7F7 & 0xFFFFFF, 0x7FB238, 0x000000}) {
            int bg = Palette.over(backing, terrain);
            for (int text : new int[] {0xE6EDF3, 0xFF7777, 0xFFFFFF, 0xA8D8FF}) {
                ok(Palette.contrast(text, bg) >= 4.5, "text " + Integer.toHexString(text) + " on backing over " + Integer.toHexString(terrain)
                        + " is " + Palette.contrast(text, bg));
            }
        }
        ok(Palette.contrast(0xFFFFFF, 0x000000) > 20.9 && Palette.contrast(0x777777, 0x777777) == 1.0, "contrast ratio ends");
        ok(Palette.contrast(0xB8C4D0, Palette.over(0x90000000, 0xFFFFFF)) < 4.5, "the old 56% backing was too faint on white terrain");
    }
}
