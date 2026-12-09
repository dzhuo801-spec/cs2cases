package com.cs2cases.client.tooltip;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.component.CS2ItemAttributes;
import com.cs2cases.rarity.CS2Rarity;
import com.cs2cases.rarity.CS2WearGrade;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Renders CS2 rarity badge, StatTrak™ kill counter, float value, color-graded wear bar,
 * and pattern seed on ANY vanilla or modded ItemStack carrying CS2ItemAttributes.
 */
public final class CS2TooltipHelper {
    private static final int BAR_SEGMENTS = 20;

    private CS2TooltipHelper() {
    }

    public static void appendCS2Tooltip(ItemStack stack, List<Component> tooltip) {
        CS2ItemAttributes attrs = CS2CasesCommon.getAttributes(stack);
        if (attrs == null) {
            return;
        }

        // Prefix visual StatTrak™ / Gold star hint line right below title if present
        int insertIndex = Math.min(1, tooltip.size());

        MutableComponent rarityLine = Component.empty();
        if (attrs.rarity().isGold()) {
            rarityLine.append(Component.literal("★ ").withColor(CS2Rarity.EXCEEDINGLY_RARE.getRgbColor()));
        }
        rarityLine.append(attrs.rarity().getDisplayName());
        tooltip.add(insertIndex++, rarityLine);

        if (attrs.statTrak()) {
            tooltip.add(insertIndex++, Component.translatable("tooltip.cs2cases.stattrak_kills", attrs.statTrakKills())
                    .withColor(CS2ItemAttributes.STATTRAK_COLOR));
        }

        if (attrs.hasWear()) {
            CS2WearGrade grade = attrs.wearGrade();
            tooltip.add(Component.translatable(
                    "tooltip.cs2cases.wear_exterior",
                    grade.getDisplayName(),
                    Component.literal(attrs.formattedFloat()).withStyle(ChatFormatting.GRAY)
            ).withStyle(ChatFormatting.DARK_GRAY));

            tooltip.add(buildWearBar(attrs.wearFloat()));
        }

        if (!attrs.originCase().isBlank()) {
            tooltip.add(Component.translatable("tooltip.cs2cases.origin_case", attrs.originCase())
                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
    }

    public static MutableComponent buildWearBar(float wearFloat) {
        float clamped = Math.max(0.0f, Math.min(1.0f, wearFloat));
        int markerIndex = Math.min(BAR_SEGMENTS - 1, Math.max(0, (int) (clamped * BAR_SEGMENTS)));

        MutableComponent bar = Component.literal("[").withStyle(ChatFormatting.DARK_GRAY);
        for (int i = 0; i < BAR_SEGMENTS; i++) {
            float pos = (i + 0.5f) / BAR_SEGMENTS;
            int color = CS2WearGrade.fromFloat(pos).getRgbColor();
            if (i == markerIndex) {
                bar.append(Component.literal("◆").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
            } else {
                bar.append(Component.literal("▬").withColor(color));
            }
        }
        bar.append(Component.literal("]").withStyle(ChatFormatting.DARK_GRAY));
        return bar;
    }
}
