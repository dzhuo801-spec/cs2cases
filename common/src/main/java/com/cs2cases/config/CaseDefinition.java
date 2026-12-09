package com.cs2cases.config;

import com.cs2cases.rarity.CS2Rarity;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Complete definition of a customizable CS2 Weapon Case, including survival drop settings.
 */
public record CaseDefinition(
        String id,
        String displayName,
        String description,
        int accentColor,
        boolean requiresKey,
        String requiredKeyId,
        String keyDisplayName,
        boolean allowUniversalKey,
        double mobDropChance,
        double bossDropChance,
        double keyMobDropChance,
        List<CaseEntry> entries
) {
    public static final Codec<CaseDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(CaseDefinition::id),
            Codec.STRING.optionalFieldOf("display_name", "Custom Weapon Case").forGetter(CaseDefinition::displayName),
            Codec.STRING.optionalFieldOf("description", "").forGetter(CaseDefinition::description),
            Codec.INT.optionalFieldOf("accent_color", 0xE5A93B).forGetter(CaseDefinition::accentColor),
            Codec.BOOL.optionalFieldOf("requires_key", true).forGetter(CaseDefinition::requiresKey),
            Codec.STRING.optionalFieldOf("required_key_id", "").forGetter(CaseDefinition::requiredKeyId),
            Codec.STRING.optionalFieldOf("key_display_name", "").forGetter(CaseDefinition::keyDisplayName),
            Codec.BOOL.optionalFieldOf("allow_universal_key", true).forGetter(CaseDefinition::allowUniversalKey),
            Codec.DOUBLE.optionalFieldOf("mob_drop_chance", 0.03).forGetter(CaseDefinition::mobDropChance),
            Codec.DOUBLE.optionalFieldOf("boss_drop_chance", 0.50).forGetter(CaseDefinition::bossDropChance),
            Codec.DOUBLE.optionalFieldOf("key_mob_drop_chance", 0.015).forGetter(CaseDefinition::keyMobDropChance),
            CaseEntry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(CaseDefinition::entries)
    ).apply(instance, CaseDefinition::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CaseDefinition> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public CaseDefinition decode(RegistryFriendlyByteBuf buf) {
            String id = ByteBufCodecs.STRING_UTF8.decode(buf);
            String displayName = ByteBufCodecs.STRING_UTF8.decode(buf);
            String description = ByteBufCodecs.STRING_UTF8.decode(buf);
            int accentColor = ByteBufCodecs.INT.decode(buf);
            boolean requiresKey = ByteBufCodecs.BOOL.decode(buf);
            String requiredKeyId = ByteBufCodecs.STRING_UTF8.decode(buf);
            String keyDisplayName = ByteBufCodecs.STRING_UTF8.decode(buf);
            boolean allowUniversalKey = ByteBufCodecs.BOOL.decode(buf);
            double mobDropChance = ByteBufCodecs.DOUBLE.decode(buf);
            double bossDropChance = ByteBufCodecs.DOUBLE.decode(buf);
            double keyMobDropChance = ByteBufCodecs.DOUBLE.decode(buf);
            int count = ByteBufCodecs.VAR_INT.decode(buf);
            List<CaseEntry> list = new ArrayList<>(Math.max(0, count));
            for (int i = 0; i < count; i++) {
                list.add(CaseEntry.STREAM_CODEC.decode(buf));
            }
            return new CaseDefinition(
                    id, displayName, description, accentColor,
                    requiresKey, requiredKeyId, keyDisplayName,
                    allowUniversalKey, mobDropChance, bossDropChance, keyMobDropChance,
                    list
            );
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, CaseDefinition value) {
            ByteBufCodecs.STRING_UTF8.encode(buf, value.id);
            ByteBufCodecs.STRING_UTF8.encode(buf, value.displayName);
            ByteBufCodecs.STRING_UTF8.encode(buf, value.description);
            ByteBufCodecs.INT.encode(buf, value.accentColor);
            ByteBufCodecs.BOOL.encode(buf, value.requiresKey);
            ByteBufCodecs.STRING_UTF8.encode(buf, value.requiredKeyId);
            ByteBufCodecs.STRING_UTF8.encode(buf, value.keyDisplayName);
            ByteBufCodecs.BOOL.encode(buf, value.allowUniversalKey);
            ByteBufCodecs.DOUBLE.encode(buf, value.mobDropChance);
            ByteBufCodecs.DOUBLE.encode(buf, value.bossDropChance);
            ByteBufCodecs.DOUBLE.encode(buf, value.keyMobDropChance);
            ByteBufCodecs.VAR_INT.encode(buf, value.entries.size());
            for (CaseEntry entry : value.entries) {
                CaseEntry.STREAM_CODEC.encode(buf, entry);
            }
        }
    };

    public CaseDefinition {
        id = CaseManager.sanitizeId(id);
        if (displayName == null || displayName.isBlank()) {
            displayName = id;
        }
        if (description == null) {
            description = "";
        }
        accentColor = accentColor & 0xFFFFFF;
        requiredKeyId = requiredKeyId == null ? "" : CaseManager.sanitizeId(requiredKeyId);
        if (keyDisplayName == null) {
            keyDisplayName = "";
        }
        mobDropChance = clampRate(mobDropChance);
        bossDropChance = clampRate(bossDropChance);
        keyMobDropChance = clampRate(keyMobDropChance);
        if (entries == null) {
            entries = List.of();
        } else {
            List<CaseEntry> valid = new ArrayList<>();
            for (CaseEntry entry : entries) {
                if (entry != null && !entry.item().isEmpty()) {
                    valid.add(entry);
                }
            }
            entries = Collections.unmodifiableList(valid);
        }
    }

    private static double clampRate(double v) {
        if (!Double.isFinite(v)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, v));
    }

    public String effectiveKeyId() {
        if (!requiresKey) {
            return "";
        }
        return requiredKeyId.isBlank() ? id + "_key" : requiredKeyId;
    }

    public String effectiveKeyDisplayName() {
        if (!keyDisplayName.isBlank()) {
            return keyDisplayName;
        }
        return displayName + " Key";
    }

    public double totalWeight() {
        double sum = 0.0;
        for (CaseEntry entry : entries) {
            sum += entry.weight();
        }
        return sum;
    }

    public double probabilityPercent(CaseEntry entry) {
        double total = totalWeight();
        if (total <= 0.0 || entry == null) {
            return 0.0;
        }
        return (entry.weight() / total) * 100.0;
    }

    public Map<CS2Rarity, Double> rarityProbabilitiesPercent() {
        Map<CS2Rarity, Double> result = new EnumMap<>(CS2Rarity.class);
        double total = totalWeight();
        if (total <= 0.0) {
            return result;
        }
        for (CaseEntry entry : entries) {
            result.merge(entry.rarity(), (entry.weight() / total) * 100.0, Double::sum);
        }
        return result;
    }

    public List<CaseEntry> nonGoldEntries() {
        List<CaseEntry> list = new ArrayList<>();
        for (CaseEntry entry : entries) {
            if (!entry.rarity().isGold()) {
                list.add(entry);
            }
        }
        return list;
    }

    public List<CaseEntry> goldEntries() {
        List<CaseEntry> list = new ArrayList<>();
        for (CaseEntry entry : entries) {
            if (entry.rarity().isGold()) {
                list.add(entry);
            }
        }
        return list;
    }
}
