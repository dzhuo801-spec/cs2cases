package com.cs2cases.rarity;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Authentic CS2 5-tier wear/float exterior condition scale (0.00000000 - 1.00000000).
 */
public enum CS2WearGrade {
    FACTORY_NEW("factory_new", 0.00f, 0.07f, 0x55FF7F),
    MINIMAL_WEAR("minimal_wear", 0.07f, 0.15f, 0xA8F050),
    FIELD_TESTED("field_tested", 0.15f, 0.38f, 0xFFD94A),
    WELL_WORN("well_worn", 0.38f, 0.45f, 0xFF9933),
    BATTLE_SCARRED("battle_scarred", 0.45f, 1.00f, 0xE64848);

    private final String id;
    private final float minFloat;
    private final float maxFloat;
    private final int rgbColor;

    CS2WearGrade(String id, float minFloat, float maxFloat, int rgbColor) {
        this.id = id;
        this.minFloat = minFloat;
        this.maxFloat = maxFloat;
        this.rgbColor = rgbColor;
    }

    public String getId() {
        return id;
    }

    public float getMinFloat() {
        return minFloat;
    }

    public float getMaxFloat() {
        return maxFloat;
    }

    public int getRgbColor() {
        return rgbColor;
    }

    public String getTranslationKey() {
        return "wear.cs2cases." + id;
    }

    public MutableComponent getDisplayName() {
        return Component.translatable(getTranslationKey()).withColor(rgbColor);
    }

    public static CS2WearGrade fromFloat(float wearFloat) {
        float clamped = Math.max(0.0f, Math.min(1.0f, wearFloat));
        if (clamped < 0.07f) return FACTORY_NEW;
        if (clamped < 0.15f) return MINIMAL_WEAR;
        if (clamped < 0.38f) return FIELD_TESTED;
        if (clamped < 0.45f) return WELL_WORN;
        return BATTLE_SCARRED;
    }
}
