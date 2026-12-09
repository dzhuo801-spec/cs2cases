package com.cs2cases.network;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.config.CaseDefinition;
import com.cs2cases.config.CaseManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public record SaveCaseDefinitionPayload(CaseDefinition definition) implements CustomPacketPayload {
    public static final Type<SaveCaseDefinitionPayload> TYPE = new Type<>(CS2CasesCommon.id("save_case_definition"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SaveCaseDefinitionPayload> STREAM_CODEC = StreamCodec.composite(
            CaseDefinition.STREAM_CODEC, SaveCaseDefinitionPayload::definition,
            SaveCaseDefinitionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(SaveCaseDefinitionPayload payload, ServerPlayer player) {
        if (player == null || !player.hasPermissions(2)) {
            if (player != null) {
                player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.cs2cases.no_permission")
                        .withStyle(ChatFormatting.RED));
            }
            return;
        }
        boolean ok = CaseManager.saveCaseToDisk(payload.definition(), player.getServer());
        if (ok) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                    "message.cs2cases.saved_case", payload.definition().displayName(), payload.definition().id()
            ).withStyle(ChatFormatting.GREEN));
        } else {
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                    "message.cs2cases.save_failed", payload.definition().id()
            ).withStyle(ChatFormatting.RED));
        }
    }
}
