package com.cs2cases.network;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.config.CaseManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public record DeleteCaseDefinitionPayload(String caseId) implements CustomPacketPayload {
    public static final Type<DeleteCaseDefinitionPayload> TYPE = new Type<>(CS2CasesCommon.id("delete_case_definition"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DeleteCaseDefinitionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, DeleteCaseDefinitionPayload::caseId,
            DeleteCaseDefinitionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(DeleteCaseDefinitionPayload payload, ServerPlayer player) {
        if (player == null || !player.hasPermissions(2)) {
            if (player != null) {
                player.sendSystemMessage(Component.translatable("message.cs2cases.no_permission").withStyle(ChatFormatting.RED));
            }
            return;
        }
        CaseManager.deleteCase(payload.caseId(), player.getServer());
        player.sendSystemMessage(Component.translatable("message.cs2cases.deleted_case", payload.caseId())
                .withStyle(ChatFormatting.YELLOW));
    }
}
