package com.cs2cases.component;

import com.cs2cases.rarity.CS2Rarity;
import com.cs2cases.rarity.CS2WearGrade;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Locale;

/**
 * Custom 1.21.1 DataComponent attached to any vanilla or modded item unboxed from a CS2 Case.
 * Preserves full compatibility because it never modifies or replaces the underlying item class.
 */
public record CS2ItemAttributes(
        CS2Rarity rarity,
        boolean hasWear,
        float wearFloat,
        int patternSeed,
        boolean statTrak,
        int statTrakKills,
        String originCase
) {
    public static final int STATTRAK_COLOR = 0xCF6A32;

    public static final Codec<CS2ItemAttributes> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            CS2Rarity.CODEC.optionalFieldOf("rarity", CS2Rarity.MIL_SPEC).forGetter(CS2ItemAttributes::rarity),
            Codec.BOOL.optionalFieldOf("has_wear", false).forGetter(CS2ItemAttributes::hasWear),
            Codec.FLOAT.optionalFieldOf("wear_float", 0.0f).forGetter(CS2ItemAttributes::wearFloat),
            Codec.INT.optionalFieldOf("pattern_seed", 0).forGetter(CS2ItemAttributes::patternSeed),
            Codec.BOOL.optionalFieldOf("stat_trak", false).forGetter(CS2ItemAttributes::statTrak),
            Codec.INT.optionalFieldOf("stat_trak_kills", 0).forGetter(CS2ItemAttributes::statTrakKills),
            Codec.STRING.optionalFieldOf("origin_case", "").forGetter(CS2ItemAttributes::originCase)
    ).apply(instance, CS2ItemAttributes::new));

    public static final StreamCodec<ByteBuf, CS2ItemAttributes> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public CS2ItemAttributes decode(ByteBuf buf) {
            CS2Rarity rarity = CS2Rarity.STREAM_CODEC.decode(buf);
            boolean hasWear = ByteBufCodecs.BOOL.decode(buf);
            float wearFloat = ByteBufCodecs.FLOAT.decode(buf);
            int patternSeed = ByteBufCodecs.VAR_INT.decode(buf);
            boolean statTrak = ByteBufCodecs.BOOL.decode(buf);
            int statTrakKills = ByteBufCodecs.VAR_INT.decode(buf);
            String originCase = ByteBufCodecs.STRING_UTF8.decode(buf);
            return new CS2ItemAttributes(rarity, hasWear, wearFloat, patternSeed, statTrak, statTrakKills, originCase);
        }

        @Override
        public void encode(ByteBuf buf, CS2ItemAttributes value) {
            CS2Rarity.STREAM_CODEC.encode(buf, value.rarity);
            ByteBufCodecs.BOOL.encode(buf, value.hasWear);
            ByteBufCodecs.FLOAT.encode(buf, value.wearFloat);
            ByteBufCodecs.VAR_INT.encode(buf, value.patternSeed);
            ByteBufCodecs.BOOL.encode(buf, value.statTrak);
            ByteBufCodecs.VAR_INT.encode(buf, value.statTrakKills);
            ByteBufCodecs.STRING_UTF8.encode(buf, value.originCase == null ? "" : value.originCase);
        }
    };

    public CS2ItemAttributes {
        if (rarity == null) {
            rarity = CS2Rarity.MIL_SPEC;
        }
        wearFloat = Math.max(0.0f, Math.min(1.0f, wearFloat));
        patternSeed = Math.max(0, Math.min(999, patternSeed));
        statTrakKills = Math.max(0, statTrakKills);
        if (originCase == null) {
            originCase = "";
        }
    }

    public CS2WearGrade wearGrade() {
        return CS2WearGrade.fromFloat(wearFloat);
    }

    public String formattedFloat() {
        return String.format(Locale.ROOT, "%.8f", wearFloat);
    }

    public CS2ItemAttributes withIncrementedKills() {
        if (!statTrak) {
            return this;
        }
        int nextKills = statTrakKills < Integer.MAX_VALUE ? statTrakKills + 1 : statTrakKills;
        return new CS2ItemAttributes(rarity, hasWear, wearFloat, patternSeed, true, nextKills, originCase);
    }
}
