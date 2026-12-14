package dev.danielstephenson.arbor.minimap;

import dev.danielstephenson.arbor.api.ArborMod;
import dev.danielstephenson.arbor.api.Client;
import dev.danielstephenson.arbor.api.ClientWorld;
import dev.danielstephenson.arbor.api.HudCanvas;
import dev.danielstephenson.arbor.api.HudCanvas.Anchor;
import dev.danielstephenson.arbor.api.ModContext;
import dev.danielstephenson.arbor.api.ModLogger;
import java.util.Locale;
import java.util.Optional;

/**
 * The minimap mod: a round terrain map in a screen corner, from {@code Client.world()} drawn with
 * {@code HudCanvas.image}. North up, a player arrow showing the facing, N/E/S/W markers, a coordinate readout and a
 * zoom key (default M, rebindable in Controls). The server's {@code minimap} policy is obeyed: when it is off the map
 * is not drawn and the player is told once why. Config ({@code config/arbor-minimap.properties}): {@code corner}
 * (top-left, the default, which vanilla leaves free; top-right, where the status-effect icons and the scoreboard sidebar are; bottom-right, bottom-left), {@code size} (the map's width in GUI pixels, 48 to 128; changes from the Mods screen apply at once), {@code zoom-key}.
 * All drawing maths is in the pure classes of this package; this class only reads the game and draws.
 */
public final class MinimapMod implements ArborMod {
    private static final int SLOT_MAP = 0;
    private static final int SLOT_ARROW = 1;
    /** GUI pixels per map pixel: 1, so {@code size} is the map's width on screen (2 made the default disc 160 px). */
    private static final int PIXEL_SCALE = 1;
    private static final int MARGIN = 6;
    private static final int LABEL = 10; // room around the disc for N/E/S/W

    private int size = 80;
    private Anchor corner = Anchor.TOP_LEFT;
    private Zoom zoom = Zoom.initial();
    private int[] pixels;
    private int[] arrow = ArrowSprite.render(0);
    private float arrowYaw = Float.NaN;
    private int lastX = Integer.MIN_VALUE;
    private int lastZ = Integer.MIN_VALUE;
    private Zoom lastZoom;
    private int frames;
    private int loaded;
    private Client client;
    private Optional<String> lastPolicy = Optional.of("?");
    private boolean noWorldApi;
    private boolean loggedDrawn;
    /** A problem with the saved settings, shown to the player once on the action bar (the log alone is never seen). */
    private String settingsNote;

    @Override public String id() { return "arbor-minimap"; }

    @Override public String name() { return "Minimap"; }

    @Override public String version() { return "0.1.0"; }

    private ModLogger log;

    @Override
    public void onLoad(ModContext context) {
        log = context.logger();
        ModLogger log = this.log;
        applyLayout(context.config());
        context.clientEvents().onClientTick(c -> client = c);
        context.clientEvents().registerKey("zoom", "Minimap zoom", context.config().get("zoom-key", "M"), "Minimap", c -> {
            zoom = zoom.next();
            log.info("minimap: zoom " + zoom.label());
            c.showActionBar("minimap zoom " + zoom.label() + ": the map shows " + size * zoom.blocksPerPixel() + " blocks across");
        });
        context.clientEvents().onHudText(hud -> draw(hud, log, context));
        log.info("minimap: loaded (" + size + " px map, corner " + corner + ")");
    }

    /** Settings saved from the Mods screen (Configure Minimap) take effect at once, no restart. */
    @Override
    public void onConfigChanged(dev.danielstephenson.arbor.api.ModConfig config) {
        applyLayout(config);
        log.info("minimap: settings applied (" + size + " px map, corner " + corner + ")");
    }

    /** Reads size and corner; a new size gets a new pixel buffer and a redraw on the next frame (client thread). */
    private void applyLayout(dev.danielstephenson.arbor.api.ModConfig config) {
        int asked = config.getInt("size", 80);
        int newSize = Palette.clamp(asked, 48, 128) & ~1;
        corner = parseCorner(config.get("corner", "top-left"), log);
        String badCorner = corner == Anchor.TOP_LEFT && !config.get("corner", "top-left").trim().replace('_', '-').equalsIgnoreCase("top-left")
                ? "corner \"" + config.get("corner", "") + "\" is not one of top-left, top-right, bottom-left, bottom-right; using top-left" : null;
        String badSize = asked != newSize && (asked < 48 || asked > 128) ? "size " + asked + " is outside 48 to 128; using " + newSize : null;
        settingsNote = badCorner != null ? "minimap: " + badCorner : badSize != null ? "minimap: " + badSize : null;
        if (pixels == null || newSize != size) {
            pixels = new int[newSize * newSize];
            size = newSize;
            lastZoom = null; // forces a redraw at the new size
        }
    }

    private static Anchor parseCorner(String s, ModLogger log) {
        try {
            Anchor a = Anchor.valueOf(s.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
            if (a != Anchor.CENTER) {
                return a;
            }
        } catch (IllegalArgumentException e) {
            // fall through to the warning
        }
        log.warn("minimap: unknown corner '" + s + "', using top-left");
        return Anchor.TOP_LEFT;
    }

    private void draw(HudCanvas hud, ModLogger log, ModContext context) {
        Client c = client;
        if (c == null || noWorldApi) {
            return;
        }
        if (settingsNote != null) {
            c.showActionBar(settingsNote);
            settingsNote = null;
        }
        Optional<String> policy = c.serverPolicy(MinimapPolicy.KEY);
        if (!policy.equals(lastPolicy)) {
            lastPolicy = policy;
            boolean ok = MinimapPolicy.allowed(policy);
            log.info("minimap: server policy is " + policy.orElse("(none)") + (ok ? ", map shown" : ", map hidden"));
            if (!ok) {
                c.showActionBar(MinimapPolicy.note(policy));
            }
        }
        if (!MinimapPolicy.allowed(policy)) {
            return;
        }
        Optional<ClientWorld> opt;
        try {
            opt = c.world();
        } catch (UnsupportedOperationException e) {
            noWorldApi = true;
            log.warn("minimap: this Arbor has no Client.world(); the map stays off");
            return;
        }
        if (opt.isEmpty()) {
            return;
        }
        ClientWorld w = opt.get();
        int px = (int) Math.floor(w.x());
        int pz = (int) Math.floor(w.z());
        if (px != lastX || pz != lastZ || !zoom.equals(lastZoom) || frames++ % 20 == 0) {
            lastX = px;
            lastZ = pz;
            lastZoom = zoom;
            loaded = MapRenderer.render(new Terrain() {
                @Override public int color(int x, int z) { return w.topColor(x, z); }

                @Override public int height(int x, int z) { return w.topHeight(x, z); }
            }, px, pz, (int) Math.floor(w.y()), size, zoom.blocksPerPixel(), pixels);
            if (!loggedDrawn && loaded > 0) {
                loggedDrawn = true;
                log.info("minimap: drawn " + size + "x" + size + " around the player, " + loaded + " columns loaded, zoom "
                        + zoom.label() + ", dimension " + w.dimension());
            }
        }
        float yaw = Math.round(w.yaw() / 5f) * 5f;
        if (yaw != arrowYaw) {
            arrowYaw = yaw;
            arrow = ArrowSprite.render(yaw);
        }
        int mapPx = size * PIXEL_SCALE;
        int total = mapPx + 2 * LABEL;
        int left = hud.anchorX(corner, MARGIN, total);
        int top = hud.anchorY(corner, MARGIN, total + 2 * hud.lineHeight() + 6);
        int mx = left + LABEL;
        int my = top + LABEL;
        hud.image(SLOT_MAP, pixels, size, size, mx, my, PIXEL_SCALE);
        hud.image(SLOT_ARROW, arrow, ArrowSprite.SIZE, ArrowSprite.SIZE, mx + mapPx / 2 - ArrowSprite.SIZE / 2,
                my + mapPx / 2 - ArrowSprite.SIZE / 2, 1);
        if (loaded == 0) {
            String wait = "loading...";
            hud.text(wait, mx + (mapPx - hud.textWidth(wait)) / 2, my + mapPx / 2 + ArrowSprite.SIZE / 2 + 2, 0xFFB8C4D0);
        }
        letter(hud, "N", mx + mapPx / 2, top + 1, 0xFFFF5555);
        letter(hud, "S", mx + mapPx / 2, my + mapPx + 1, 0xFFB8C4D0);
        letter(hud, "W", left + 2, my + mapPx / 2 - hud.lineHeight() / 2 + 1, 0xFFB8C4D0);
        letter(hud, "E", mx + mapPx + 3, my + mapPx / 2 - hud.lineHeight() / 2 + 1, 0xFFB8C4D0);
        int ty = my + mapPx + LABEL + 2;
        String coords = Compass.coords(w.x(), w.y(), w.z());
        String facing = Compass.facing(w.yaw()) + "   zoom " + zoom.label();
        int pw = Math.max(hud.textWidth(coords), hud.textWidth(facing)) + 8;
        int panelX = left + (total - pw) / 2;
        hud.fill(panelX, ty - 2, pw, 2 * hud.lineHeight() + 4, 0x90000000);
        hud.text(coords, panelX + (pw - hud.textWidth(coords)) / 2, ty, 0xFFFFFFFF);
        hud.text(facing, panelX + (pw - hud.textWidth(facing)) / 2, ty + hud.lineHeight() + 1, 0xFFA8D8FF);
    }

    /** One compass letter centred on {@code cx} (the anchor of its x), with a shadow. */
    private static void letter(HudCanvas hud, String s, int cx, int y, int color) {
        hud.text(s, cx - hud.textWidth(s) / 2, y, color);
    }
}
