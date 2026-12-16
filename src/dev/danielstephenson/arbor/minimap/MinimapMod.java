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
    private static final int LABEL = Layout.LABEL; // room around the disc for N/E/S/W
    /** A dark backing behind every text on the map: about 80% black keeps the light text above 4.5:1 on any terrain. */
    static final int BACKING = 0xD0000000;

    /** The wanted size from the settings; the drawn size is {@link Layout#fit} of it and can be smaller. */
    private int size = 80;
    private Anchor corner = Anchor.TOP_LEFT;
    private Zoom zoom = Zoom.initial();
    private int[] pixels;
    private int drawnSize = -1;
    private int[] arrow = ArrowSprite.render(0);
    private float arrowYaw = Float.NaN;
    private final RedrawGate redraw = new RedrawGate();
    private final PolicyGate gate = new PolicyGate();
    private PolicyGate.State state = PolicyGate.State.WAITING;
    private String lastDimension = "";
    private boolean netherNoted;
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
        // A new session (join, server switch, session restart) starts held back until the policy is known.
        context.clientEvents().onJoinWorld(c -> newSession());
        context.clientEvents().onLeaveWorld(c -> {
            newSession();
            client = null;
        });
        context.clientEvents().registerKey("zoom", "Minimap zoom", context.config().get("zoom-key", "M"), "Minimap", c -> {
            if (state != PolicyGate.State.SHOWN) {
                if (state == PolicyGate.State.OFF) {
                    c.showActionBar(MinimapPolicy.note(lastPolicy));
                }
                return; // the zoom key does nothing, and tells nothing, while the map is off
            }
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
        size = newSize;
        redraw.invalidate();
    }

    /** Forgets everything about the last session: policy, drawn pixels, dimension. Client thread. */
    private void newSession() {
        gate.reset();
        state = PolicyGate.State.WAITING;
        lastPolicy = Optional.of("?");
        lastDimension = "";
        netherNoted = false;
        drawnSize = -1;
        pixels = null;
        redraw.invalidate();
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
        // Fail closed: if the policy cannot be read the server's wish is unknown, so the map is not drawn.
        Optional<String> policy;
        try {
            policy = c.serverPolicy(MinimapPolicy.KEY);
        } catch (UnsupportedOperationException e) {
            noWorldApi = true;
            log.warn("minimap: this Arbor cannot report server policies; the map stays off");
            return;
        }
        PolicyGate.State next = gate.decide(policy, c.tickCount());
        if (policy.isPresent() && !policy.equals(lastPolicy) || next != state && next == PolicyGate.State.OFF) {
            lastPolicy = policy;
            log.info("minimap: server policy is " + policy.orElse("(none)") + (next == PolicyGate.State.OFF ? ", map hidden" : ", map shown"));
            if (next == PolicyGate.State.OFF) {
                c.showActionBar(MinimapPolicy.note(policy));
            }
        }
        if (next != state) {
            state = next;
            if (next != PolicyGate.State.SHOWN) {
                pixels = null; // nothing of the map is kept while it is hidden
                drawnSize = -1;
                redraw.invalidate();
            }
        }
        if (state != PolicyGate.State.SHOWN) {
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
        String dimension = w.dimension();
        if (!dimension.equals(lastDimension)) {
            lastDimension = dimension;
            redraw.invalidate();
            pixels = null; // nothing of the old dimension is kept
            drawnSize = -1;
            netherNoted = false;
        }
        if (!Dimensions.hasSurface(dimension)) {
            if (!netherNoted) {
                netherNoted = true;
                c.showActionBar("minimap: this dimension has no surface to map");
            }
            return;
        }
        int mapSize = Layout.fit(corner, hud.width(), hud.height(), size, MARGIN, hud.lineHeight());
        if (pixels == null || mapSize != drawnSize) {
            pixels = new int[mapSize * mapSize];
            drawnSize = mapSize;
        }
        int px = (int) Math.floor(w.x());
        int pz = (int) Math.floor(w.z());
        if (redraw.shouldRedraw(System.nanoTime() / 1_000_000L, px, pz, zoom.blocksPerPixel(), mapSize, dimension)) {
            loaded = MapRenderer.render(new Terrain() {
                @Override public int color(int x, int z) { return w.topColor(x, z); }

                @Override public int height(int x, int z) { return w.topHeight(x, z); }
            }, px, pz, (int) Math.floor(w.y()), mapSize, zoom.blocksPerPixel(), pixels);
            if (!loggedDrawn && loaded > 0) {
                loggedDrawn = true;
                log.info("minimap: drawn " + mapSize + "x" + mapSize + " around the player, " + loaded + " columns loaded, zoom "
                        + zoom.label() + ", dimension " + dimension);
            }
        }
        float yaw = Math.round(w.yaw() / 5f) * 5f;
        if (yaw != arrowYaw) {
            arrowYaw = yaw;
            arrow = ArrowSprite.render(yaw);
        }
        int mapPx = mapSize * PIXEL_SCALE;
        int total = mapPx + 2 * LABEL;
        int left = hud.anchorX(corner, MARGIN, total);
        int top = hud.anchorY(corner, MARGIN + Layout.reservedY(corner), total + Layout.footer(hud.lineHeight()) - LABEL);
        int mx = left + LABEL;
        int my = top + LABEL;
        hud.image(SLOT_MAP, pixels, mapSize, mapSize, mx, my, PIXEL_SCALE);
        hud.image(SLOT_ARROW, arrow, ArrowSprite.SIZE, ArrowSprite.SIZE, mx + mapPx / 2 - ArrowSprite.SIZE / 2,
                my + mapPx / 2 - ArrowSprite.SIZE / 2, 1);
        if (loaded == 0) {
            String wait = "loading...";
            int ww = hud.textWidth(wait);
            int wx = mx + (mapPx - ww) / 2;
            int wy = my + mapPx / 2 + ArrowSprite.SIZE / 2 + 2;
            hud.fill(wx - 2, wy - 1, ww + 4, hud.lineHeight() + 1, BACKING);
            hud.text(wait, wx, wy, 0xFFE6EDF3);
        }
        letter(hud, "N", mx + mapPx / 2, top + 1, 0xFFFF7777);
        letter(hud, "S", mx + mapPx / 2, my + mapPx + 1, 0xFFE6EDF3);
        letter(hud, "W", left + 2, my + mapPx / 2 - hud.lineHeight() / 2 + 1, 0xFFE6EDF3);
        letter(hud, "E", mx + mapPx + 3, my + mapPx / 2 - hud.lineHeight() / 2 + 1, 0xFFE6EDF3);
        int ty = my + mapPx + LABEL + 2;
        String coords = Compass.coords(w.x(), w.y(), w.z());
        String facing = Compass.facing(w.yaw()) + "   zoom " + zoom.label();
        int pw = Math.max(hud.textWidth(coords), hud.textWidth(facing)) + 8;
        int panelX = left + (total - pw) / 2;
        hud.fill(panelX, ty - 2, pw, 2 * hud.lineHeight() + 4, BACKING);
        hud.text(coords, panelX + (pw - hud.textWidth(coords)) / 2, ty, 0xFFFFFFFF);
        hud.text(facing, panelX + (pw - hud.textWidth(facing)) / 2, ty + hud.lineHeight() + 1, 0xFFA8D8FF);
    }

    /** One compass letter centred on {@code cx} (the anchor of its x), on a dark backing so it reads on any terrain. */
    private static void letter(HudCanvas hud, String s, int cx, int y, int color) {
        int w = hud.textWidth(s);
        hud.fill(cx - w / 2 - 1, y - 1, w + 2, hud.lineHeight(), BACKING);
        hud.text(s, cx - w / 2, y, color);
    }
}
