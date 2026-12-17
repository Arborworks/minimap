package dev.danielstephenson.arbor.minimap;

import dev.danielstephenson.arbor.api.HudCanvas.Anchor;

/**
 * Picks the map size that fits the screen and keeps clear of the vanilla HUD. Pure. The wanted size (the setting) is
 * a ceiling; a small window or a large GUI scale shrinks the map instead of letting it run off the screen. Vanilla
 * parts avoided: the hotbar (182 wide, centred, with its side items), boss bars (182 wide, centred, at the top), the
 * chat (bottom-left) and the status-effect icons (top-right). When the screen is too narrow to avoid the centre
 * column at the smallest size, the centre is ignored (a map that is always hidden is worse than one that overlaps a
 * boss bar for a moment).
 */
public final class Layout {
    public static final int MIN_SIZE = 48;
    static final int CENTRE = 182;
    static final int HOTBAR_SIDE_ITEMS = 32;
    static final int CHAT_HEIGHT = 100;
    static final int EFFECTS_HEIGHT = 56;
    /** Room around the disc for the N/E/S/W letters. */
    public static final int LABEL = 10;

    private Layout() {
    }

    /** Vertical GUI pixels at the screen edge the corner keeps free (chat bottom-left, effect icons top-right). */
    public static int reservedY(Anchor corner) {
        return switch (corner) {
            case BOTTOM_LEFT -> CHAT_HEIGHT;
            case TOP_RIGHT -> EFFECTS_HEIGHT;
            default -> 0;
        };
    }

    /** Height of everything under the disc: the letter row and the two-line coordinate panel. */
    public static int footer(int lineHeight) {
        return LABEL + 2 * lineHeight + 8;
    }

    /**
     * The map width in pixels to draw: {@code wanted} (even), shrunk to fit, never below {@link #MIN_SIZE}; the map
     * is drawn at {@link #MIN_SIZE} even if nothing fits, because hiding it would look like a bug.
     */
    public static int fit(Anchor corner, int screenW, int screenH, int wanted, int margin, int lineHeight) {
        int size = wanted & ~1;
        int heightRoom = screenH - 2 * margin - reservedY(corner) - LABEL - footer(lineHeight);
        size = Math.min(size, heightRoom);
        int side = (screenW - CENTRE) / 2 - margin - 2 * LABEL;
        if (corner == Anchor.BOTTOM_LEFT || corner == Anchor.BOTTOM_RIGHT) {
            side -= HOTBAR_SIDE_ITEMS;
        }
        if (side >= MIN_SIZE) {
            size = Math.min(size, side);
        }
        return Math.max(MIN_SIZE, size & ~1);
    }
}
