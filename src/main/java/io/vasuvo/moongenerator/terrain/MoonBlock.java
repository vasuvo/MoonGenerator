package io.vasuvo.moongenerator.terrain;

/**
 * Every block the terrain core can place.
 *
 * <p>The core uses this enum instead of Bukkit's {@code Material} so it can run (and be tested)
 * without a server. The Bukkit adapter maps each constant to the {@code Material} of the same
 * name, so constant names must match Minecraft block ids exactly. {@link #previewColor} is only
 * used by the preview renderer.
 */
public enum MoonBlock {
    AIR(0x000000),
    CAVE_AIR(0x000000),
    BEDROCK(0x333333),
    STONE(0x7D7D7D),
    DEEPSLATE(0x4D4D52),
    ANDESITE(0x888889),
    TUFF(0x6C6D66),
    SMOOTH_BASALT(0x48484E),
    CALCITE(0xDFE0DC),
    GRAY_CONCRETE_POWDER(0x4C5154),
    LIGHT_GRAY_CONCRETE_POWDER(0x9A9A94),
    WHITE_CONCRETE_POWDER(0xE1E3E3),
    LAVA(0xD45A12),

    COAL_ORE(0x2E2E2E),
    DEEPSLATE_COAL_ORE(0x2A2A2E),
    IRON_ORE(0xC9A27E),
    DEEPSLATE_IRON_ORE(0xA88B70),
    COPPER_ORE(0xC8693E),
    DEEPSLATE_COPPER_ORE(0xA65C3C),
    GOLD_ORE(0xF4D33D),
    DEEPSLATE_GOLD_ORE(0xD2B13A),
    REDSTONE_ORE(0xC21A1A),
    DEEPSLATE_REDSTONE_ORE(0xA01818),
    LAPIS_ORE(0x2350B5),
    DEEPSLATE_LAPIS_ORE(0x1F4597),
    DIAMOND_ORE(0x5DECF5),
    DEEPSLATE_DIAMOND_ORE(0x4FC8D0),
    EMERALD_ORE(0x17DD62),
    DEEPSLATE_EMERALD_ORE(0x14B853);

    /** RGB colour used by the preview renderer. */
    public final int previewColor;

    MoonBlock(int previewColor) {
        this.previewColor = previewColor;
    }

    /** True for both air variants. */
    public boolean isAir() {
        return this == AIR || this == CAVE_AIR;
    }
}
