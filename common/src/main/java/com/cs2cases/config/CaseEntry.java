package com.cs2cases.config;

import com.cs2cases.rarity.CS2Rarity;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * Single configurable drop entry inside a CS2 Case.
 * Uses Minecraft 1.21.1 ItemStack.CODEC so any vanilla or modded item with full
 * enchantments, custom names, trims, or modded DataComponents is preserved losslessly.
 */
public record CaseEntry(
        ItemStack item,
        int minCount,
        int maxCount,
        double weight,
        CS2Rarity rarity,
        boolean wearEnabled,
        float minFloat,
        float maxFloat,
        double statTrakChance
) {
    /**
     * Supports both full ItemStack JSON object ({"id":"...","count":1,"components":{...}})
     * and convenient string shorthand ("minecraft:diamond") for hand-edited configs.
     */
    public static final Codec<ItemStack> FLEXIBLE_ITEM_CODEC = Codec.either(
            ItemStack.CODEC,
            BuiltInRegistries.ITEM.byNameCodec()
    ).xmap(
            either -> either.map(ItemStack::copy, ItemStack::new),
            stack -> Either.left(stack.copyWithCount(1))
    );

    public static final Codec<CaseEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            FLEXIBLE_ITEM_CODEC.fieldOf("item").forGetter(CaseEntry::item),
            Codec.INT.optionalFieldOf("min_count", 1).forGetter(CaseEntry::minCount),
            Codec.INT.optionalFieldOf("max_count", 1).forGetter(CaseEntry::maxCount),
            Codec.DOUBLE.optionalFieldOf("weight", 10.0).forGetter(CaseEntry::weight),
            CS2Rarity.CODEC.optionalFieldOf("rarity", CS2Rarity.MIL_SPEC).forGetter(CaseEntry::rarity),
            Codec.BOOL.optionalFieldOf("wear_enabled", true).forGetter(CaseEntry::wearEnabled),
            Codec.FLOAT.optionalFieldOf("min_float", 0.0f).forGetter(CaseEntry::minFloat),
            Codec.FLOAT.optionalFieldOf("max_float", 1.0f).forGetter(CaseEntry::maxFloat),
            Codec.DOUBLE.optionalFieldOf("stat_trak_chance", 0.10).forGetter(CaseEntry::statTrakChance)
    ).apply(instance, CaseEntry::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CaseEntry> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public CaseEntry decode(RegistryFriendlyByteBuf buf) {
            ItemStack stack = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
            int minCount = ByteBufCodecs.VAR_INT.decode(buf);
            int maxCount = ByteBufCodecs.VAR_INT.decode(buf);
            double weight = ByteBufCodecs.DOUBLE.decode(buf);
            CS2Rarity rarity = CS2Rarity.STREAM_CODEC.decode(buf);
            boolean wearEnabled = ByteBufCodecs.BOOL.decode(buf);
            float minFloat = ByteBufCodecs.FLOAT.decode(buf);
            float maxFloat = ByteBufCodecs.FLOAT.decode(buf);
            double statTrakChance = ByteBufCodecs.DOUBLE.decode(buf);
            return new CaseEntry(stack, minCount, maxCount, weight, rarity, wearEnabled, minFloat, maxFloat, statTrakChance);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, CaseEntry value) {
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, value.item.copyWithCount(1));
            ByteBufCodecs.VAR_INT.encode(buf, value.minCount);
            ByteBufCodecs.VAR_INT.encode(buf, value.maxCount);
            ByteBufCodecs.DOUBLE.encode(buf, value.weight);
            CS2Rarity.STREAM_CODEC.encode(buf, value.rarity);
            ByteBufCodecs.BOOL.encode(buf, value.wearEnabled);
            ByteBufCodecs.FLOAT.encode(buf, value.minFloat);
            ByteBufCodecs.FLOAT.encode(buf, value.maxFloat);
            ByteBufCodecs.DOUBLE.encode(buf, value.statTrakChance);
        }
    };

    public CaseEntry {
        item = (item == null || item.isEmpty()) ? ItemStack.EMPTY : item.copyWithCount(1);
        minCount = Math.max(1, Math.min(6400, minCount));
        maxCount = Math.max(minCount, Math.min(6400, maxCount));
        if (!Double.isFinite(weight) || weight <= 0.0) {
            weight = 0.0001;
        }
        if (rarity == null) {
            rarity = CS2Rarity.MIL_SPEC;
        }
        minFloat = Math.max(0.0f, Math.min(1.0f, Float.isFinite(minFloat) ? minFloat : 0.0f));
        maxFloat = Math.max(minFloat, Math.min(1.0f, Float.isFinite(maxFloat) ? maxFloat : 1.0f));
        statTrakChance = Math.max(0.0, Math.min(1.0, Double.isFinite(statTrakChance) ? statTrakChance : 0.0));
    }

    public ItemStack displayStack() {
        return item.copyWithCount(Math.max(1, Math.min(item.getMaxStackSize(), minCount)));
    }

    public CaseEntry withItem(ItemStack newItem) {
        return new CaseEntry(newItem, minCount, maxCount, weight, rarity, wearEnabled, minFloat, maxFloat, statTrakChance);
    }

    public CaseEntry withCounts(int newMin, int newMax) {
        return new CaseEntry(item, newMin, newMax, weight, rarity, wearEnabled, minFloat, maxFloat, statTrakChance);
    }

    public CaseEntry withWeight(double newWeight) {
        return new CaseEntry(item, minCount, maxCount, newWeight, rarity, wearEnabled, minFloat, maxFloat, statTrakChance);
    }

    public CaseEntry withRarity(CS2Rarity newRarity) {
        return new CaseEntry(item, minCount, maxCount, weight, newRarity, wearEnabled, minFloat, maxFloat, statTrakChance);
    }

    public CaseEntry withWear(boolean enabled, float newMinFloat, float newMaxFloat) {
        return new CaseEntry(item, minCount, maxCount, weight, rarity, enabled, newMinFloat, newMaxFloat, statTrakChance);
    }

    public CaseEntry withStatTrakChance(double newChance) {
        return new CaseEntry(item, minCount, maxCount, weight, rarity, wearEnabled, minFloat, maxFloat, newChance);
    }
}
