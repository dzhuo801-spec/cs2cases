package com.cs2cases.rarity;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * Authentic CS2 7-tier rarity hierarchy.
 */
public enum CS2Rarity implements StringRepresentable {
    CONSUMER("consumer", 0xFFB0C3D9, 0xB0C3D9, 0),
    INDUSTRIAL("industrial", 0xFF5E98D9, 0x5E98D9, 1),
    MIL_SPEC("mil_spec", 0xFF4B69FF, 0x4B69FF, 2),
    RESTRICTED("restricted", 0xFF8847FF, 0x8847FF, 3),
    CLASSIFIED("classified", 0xFFD32CE6, 0xD32CE6, 4),
    COVERT("covert", 0xFFEB4B4B, 0xEB4B4B, 5),
    EXCEEDINGLY_RARE("exceedingly_rare", 0xFFFFD700, 0xFFD700, 6);

    public static final Codec<CS2Rarity> CODEC = StringRepresentable.fromEnum(CS2Rarity::values);
    public static final StreamCodec<ByteBuf, CS2Rarity> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> values()[Math.max(0, Math.min(i, values().length - 1))], Enum::ordinal);

    private final String serializedName;
    private final int argbColor;
    private final int rgbColor;
    private final int tier;

    CS2Rarity(String serializedName, int argbColor, int rgbColor, int tier) {
        this.serializedName = serializedName;
        this.argbColor = argbColor;
        this.rgbColor = rgbColor;
        this.tier = tier;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }

    public int getArgbColor() {
        return argbColor;
    }

    public int getRgbColor() {
        return rgbColor;
    }

    public int getTier() {
        return tier;
    }

    public boolean isGold() {
        return this == EXCEEDINGLY_RARE;
    }

    public boolean isCovertOrHigher() {
        return this.tier >= COVERT.tier;
    }

    public String getTranslationKey() {
        return "rarity.cs2cases." + serializedName;
    }

    public MutableComponent getDisplayName() {
        return Component.translatable(getTranslationKey()).withColor(rgbColor);
    }

    public CS2Rarity next() {
        CS2Rarity[] all = values();
        return all[(this.ordinal() + 1) % all.length];
    }

    public CS2Rarity previous() {
        CS2Rarity[] all = values();
        return all[(this.ordinal() - 1 + all.length) % all.length];
    }

    public static CS2Rarity byName(String name) {
        if (name == null) {
            return MIL_SPEC;
        }
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        for (CS2Rarity rarity : values()) {
            if (rarity.serializedName.equals(normalized)) {
                return rarity;
            }
        }
        return MIL_SPEC;
    }
}
