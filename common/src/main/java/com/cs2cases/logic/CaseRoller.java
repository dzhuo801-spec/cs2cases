package com.cs2cases.logic;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.component.CS2ItemAttributes;
import com.cs2cases.config.CaseDefinition;
import com.cs2cases.config.CaseEntry;
import com.cs2cases.rarity.CS2Rarity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Pure, server-authoritative CS2 Case roller and reward generator.
 */
public final class CaseRoller {
    public static final int DEFAULT_STRIP_LENGTH = 65;
    public static final int DEFAULT_WIN_INDEX = 52;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private CaseRoller() {
    }

    public record RollCard(ItemStack displayStack, CS2Rarity rarity, int quantity, boolean statTrak) {
        public static final StreamCodec<RegistryFriendlyByteBuf, RollCard> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public RollCard decode(RegistryFriendlyByteBuf buf) {
                ItemStack stack = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
                CS2Rarity rarity = CS2Rarity.STREAM_CODEC.decode(buf);
                int quantity = ByteBufCodecs.VAR_INT.decode(buf);
                boolean statTrak = ByteBufCodecs.BOOL.decode(buf);
                return new RollCard(stack, rarity, quantity, statTrak);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, RollCard value) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, value.displayStack);
                CS2Rarity.STREAM_CODEC.encode(buf, value.rarity);
                ByteBufCodecs.VAR_INT.encode(buf, value.quantity);
                ByteBufCodecs.BOOL.encode(buf, value.statTrak);
            }
        };
    }

    public record RollOutcome(
            CaseEntry winningEntry,
            int quantity,
            CS2ItemAttributes attributes,
            List<ItemStack> rewardStacks,
            List<RollCard> strip,
            int winIndex,
            float landingOffset
    ) {
    }

    public static CaseEntry pickWeighted(List<CaseEntry> entries, Random rng) {
        if (entries == null || entries.isEmpty()) {
            throw new IllegalArgumentException("Case entries must not be empty");
        }
        double totalWeight = 0.0;
        for (CaseEntry entry : entries) {
            totalWeight += Math.max(0.0, entry.weight());
        }
        if (totalWeight <= 0.0) {
            return entries.get(rng.nextInt(entries.size()));
        }
        double r = rng.nextDouble() * totalWeight;
        double cumulative = 0.0;
        for (CaseEntry entry : entries) {
            cumulative += Math.max(0.0, entry.weight());
            if (r < cumulative) {
                return entry;
            }
        }
        return entries.get(entries.size() - 1);
    }

    public static int rollQuantity(CaseEntry entry, Random rng) {
        int min = Math.max(1, entry.minCount());
        int max = Math.max(min, entry.maxCount());
        if (min == max) {
            return min;
        }
        return min + rng.nextInt(max - min + 1);
    }

    public static CS2ItemAttributes rollAttributes(CaseEntry entry, String caseDisplayName, Random rng) {
        boolean hasWear = entry.wearEnabled();
        float wearFloat = 0.0f;
        int patternSeed = 0;
        if (hasWear) {
            float minF = entry.minFloat();
            float maxF = Math.max(minF, entry.maxFloat());
            wearFloat = minF + rng.nextFloat() * (maxF - minF);
            patternSeed = rng.nextInt(1000);
        }
        boolean statTrak = entry.statTrakChance() > 0.0 && rng.nextDouble() < entry.statTrakChance();
        return new CS2ItemAttributes(
                entry.rarity(),
                hasWear,
                wearFloat,
                patternSeed,
                statTrak,
                0,
                caseDisplayName == null ? "" : caseDisplayName
        );
    }

    public static List<ItemStack> buildRewardStacks(CaseEntry entry, int totalQuantity, CS2ItemAttributes attributes) {
        List<ItemStack> stacks = new ArrayList<>();
        ItemStack template = entry.item().copyWithCount(1);
        if (template.isEmpty()) {
            return stacks;
        }
        if (CS2CasesCommon.CS2_ATTRIBUTES_COMPONENT != null && attributes != null) {
            template.set(CS2CasesCommon.CS2_ATTRIBUTES_COMPONENT.get(), attributes);
        }
        int maxStack = Math.max(1, template.getMaxStackSize());
        int remaining = Math.max(1, totalQuantity);
        while (remaining > 0) {
            int take = Math.min(remaining, maxStack);
            ItemStack chunk = template.copyWithCount(take);
            stacks.add(chunk);
            remaining -= take;
        }
        return stacks;
    }

    public static RollOutcome rollCase(CaseDefinition caseDef) {
        return rollCase(caseDef, SECURE_RANDOM);
    }

    public static RollOutcome rollCase(CaseDefinition caseDef, Random rng) {
        List<CaseEntry> entries = caseDef.entries();
        if (entries.isEmpty()) {
            throw new IllegalStateException("Cannot roll empty case: " + caseDef.id());
        }

        CaseEntry winner = pickWeighted(entries, rng);
        int winQty = rollQuantity(winner, rng);
        CS2ItemAttributes winAttrs = rollAttributes(winner, caseDef.displayName(), rng);
        List<ItemStack> rewards = buildRewardStacks(winner, winQty, winAttrs);

        ItemStack winPreviewStack = rewards.isEmpty()
                ? winner.item().copyWithCount(1)
                : rewards.get(0).copyWithCount(Math.min(winQty, Math.max(1, rewards.get(0).getMaxStackSize())));

        List<RollCard> strip = new ArrayList<>(DEFAULT_STRIP_LENGTH);
        for (int i = 0; i < DEFAULT_STRIP_LENGTH; i++) {
            if (i == DEFAULT_WIN_INDEX) {
                strip.add(new RollCard(winPreviewStack, winner.rarity(), winQty, winAttrs.statTrak()));
            } else {
                CaseEntry decoy = pickWeighted(entries, rng);
                int decoyQty = rollQuantity(decoy, rng);
                boolean decoyST = decoy.statTrakChance() > 0.0 && rng.nextDouble() < decoy.statTrakChance();
                ItemStack decoyStack = decoy.item().copyWithCount(Math.min(decoyQty, Math.max(1, decoy.item().getMaxStackSize())));
                strip.add(new RollCard(decoyStack, decoy.rarity(), decoyQty, decoyST));
            }
        }

        // Authentic CS2 sub-card offset (-0.42 to +0.42 of card width) for realistic near-miss suspense
        float landingOffset = (rng.nextFloat() * 0.84f) - 0.42f;
        return new RollOutcome(winner, winQty, winAttrs, rewards, strip, DEFAULT_WIN_INDEX, landingOffset);
    }
}
