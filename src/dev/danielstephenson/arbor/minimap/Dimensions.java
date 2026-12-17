package dev.danielstephenson.arbor.minimap;

/** Which dimensions have a surface worth mapping. Pure. */
public final class Dimensions {
    private Dimensions() {
    }

    /**
     * False for the Nether: its top block is the bedrock roof, a map of which is misleading (and says nothing about
     * the open space below). The Overworld, the End and any other dimension are mapped.
     */
    public static boolean hasSurface(String dimensionId) {
        return !"minecraft:the_nether".equals(dimensionId);
    }
}
