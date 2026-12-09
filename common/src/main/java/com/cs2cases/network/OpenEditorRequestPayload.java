package com.cs2cases.network;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.platform.Services;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public record OpenEditorRequestPayload(String caseId) implements CustomPacketPayload {
    public static final Type<OpenEditorRequestPayload> TYPE = new Type<>(CS2CasesCommon.id("open_editor_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenEditorRequestPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, OpenEditorRequestPayload::caseId,
            OpenEditorRequestPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(OpenEditorRequestPayload payload, ServerPlayer player) {
        if (player == null || !player.hasPermissions(2)) {
            if (player != null) {
                player.sendSystemMessage(Component.translatable("message.cs2cases.no_permission").withStyle(ChatFormatting.RED));
            }
            return;
        }
        Services.PLATFORM.openCaseEditorMenu(player, payload.caseId());
    }
}
