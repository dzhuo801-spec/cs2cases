package com.cs2cases.item;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.config.CaseDefinition;
import com.cs2cases.config.CaseManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Optional;

public class CaseKeyItem extends Item {

    public CaseKeyItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        String keyId = CS2CasesCommon.getKeyId(stack);
        if (CS2CasesCommon.UNIVERSAL_KEY_ID.equals(keyId)) {
            return Component.translatable("item.cs2cases.universal_key").withStyle(ChatFormatting.GOLD);
        }
        if (!keyId.isEmpty()) {
            Optional<CaseDefinition> linked = CaseManager.findCaseByKeyId(keyId, true);
            if (linked.isPresent()) {
                return Component.literal(linked.get().effectiveKeyDisplayName()).withStyle(ChatFormatting.YELLOW);
            }
            return Component.translatable("item.cs2cases.case_key.named", keyId).withStyle(ChatFormatting.YELLOW);
        }
        return super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String keyId = CS2CasesCommon.getKeyId(stack);
        if (CS2CasesCommon.UNIVERSAL_KEY_ID.equals(keyId)) {
            tooltip.add(Component.translatable("tooltip.cs2cases.universal_key_desc").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.cs2cases.universal_key_hint").withStyle(ChatFormatting.GREEN));
            return;
        }
        if (keyId.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.cs2cases.unbound_key").withStyle(ChatFormatting.GRAY));
            return;
        }
        Optional<CaseDefinition> linked = CaseManager.findCaseByKeyId(keyId, true);
        if (linked.isPresent()) {
            tooltip.add(Component.translatable("tooltip.cs2cases.unlocks_case", linked.get().displayName())
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.cs2cases.key_id", keyId).withStyle(ChatFormatting.DARK_GRAY));
    }
}
