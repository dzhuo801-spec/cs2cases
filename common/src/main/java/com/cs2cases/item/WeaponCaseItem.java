package com.cs2cases.item;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.config.CaseDefinition;
import com.cs2cases.config.CaseManager;
import com.cs2cases.platform.ClientBridge;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

public class WeaponCaseItem extends Item {

    public WeaponCaseItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        String caseId = CS2CasesCommon.getCaseId(stack);
        if (!caseId.isEmpty()) {
            Optional<CaseDefinition> def = CaseManager.getClientCase(caseId);
            if (def.isPresent()) {
                return Component.literal(def.get().displayName()).withColor(def.get().accentColor());
            }
            return Component.translatable("item.cs2cases.weapon_case.named", caseId).withStyle(ChatFormatting.GOLD);
        }
        return super.getName(stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        String caseId = CS2CasesCommon.getCaseId(stack);
        if (caseId.isEmpty()) {
            // Default to first available case if unconfigured item from creative
            var all = level.isClientSide ? CaseManager.getAllClientCases() : CaseManager.getAllServerCases();
            if (!all.isEmpty()) {
                caseId = all.iterator().next().id();
            }
        }

        if (caseId.isEmpty()) {
            if (level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.cs2cases.no_case_configured").withStyle(ChatFormatting.RED), true);
            }
            return InteractionResultHolder.fail(stack);
        }

        if (level.isClientSide) {
            ClientBridge.openCasePreview(caseId, hand);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String caseId = CS2CasesCommon.getCaseId(stack);
        Optional<CaseDefinition> defOpt = CaseManager.getClientCase(caseId);
        if (defOpt.isPresent()) {
            CaseDefinition def = defOpt.get();
            if (!def.description().isBlank()) {
                tooltip.add(Component.literal(def.description()).withStyle(ChatFormatting.GRAY));
            }
            tooltip.add(Component.translatable("tooltip.cs2cases.case_items_count", def.entries().size())
                    .withStyle(ChatFormatting.AQUA));
            if (def.requiresKey()) {
                tooltip.add(Component.translatable("tooltip.cs2cases.requires_key", def.effectiveKeyDisplayName())
                        .withStyle(ChatFormatting.YELLOW));
            } else {
                tooltip.add(Component.translatable("tooltip.cs2cases.no_key_required")
                        .withStyle(ChatFormatting.GREEN));
            }
            tooltip.add(Component.translatable("tooltip.cs2cases.right_click_inspect")
                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        } else {
            tooltip.add(Component.translatable("tooltip.cs2cases.unknown_case", caseId.isEmpty() ? "none" : caseId)
                    .withStyle(ChatFormatting.RED));
        }
    }
}
