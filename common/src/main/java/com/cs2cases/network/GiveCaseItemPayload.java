package com.cs2cases.network;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.config.CaseDefinition;
import com.cs2cases.config.CaseManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

public record GiveCaseItemPayload(String caseId, boolean giveKey) implements CustomPacketPayload {
    public static final Type<GiveCaseItemPayload> TYPE = new Type<>(CS2CasesCommon.id("give_case_item"));

    public static final StreamCodec<RegistryFriendlyByteBuf, GiveCaseItemPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, GiveCaseItemPayload::caseId,
            ByteBufCodecs.BOOL, GiveCaseItemPayload::giveKey,
            GiveCaseItemPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(GiveCaseItemPayload payload, ServerPlayer player) {
        if (player == null || !player.hasPermissions(2)) {
            return;
        }
        Optional<CaseDefinition> defOpt = CaseManager.getServerCase(payload.caseId());
        if (defOpt.isEmpty()) {
            player.sendSystemMessage(Component.translatable("message.cs2cases.case_not_found", payload.caseId())
                    .withStyle(ChatFormatting.RED));
            return;
        }
        CaseDefinition def = defOpt.get();
        ItemStack stack;
        if (payload.giveKey()) {
            if (!def.requiresKey()) {
                player.sendSystemMessage(Component.translatable("tooltip.cs2cases.no_key_required")
                        .withStyle(ChatFormatting.GREEN));
                return;
            }
            stack = CS2CasesCommon.createKeyStack(def.effectiveKeyId(), 1);
        } else {
            stack = CS2CasesCommon.createCaseStack(def.id(), 1);
        }
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        player.inventoryMenu.broadcastChanges();
    }
}
