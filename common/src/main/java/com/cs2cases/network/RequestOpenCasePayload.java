package com.cs2cases.network;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.logic.PendingRewardManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;

public record RequestOpenCasePayload(String caseId, boolean mainHand) implements CustomPacketPayload {
    public static final Type<RequestOpenCasePayload> TYPE = new Type<>(CS2CasesCommon.id("request_open_case"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RequestOpenCasePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, RequestOpenCasePayload::caseId,
            ByteBufCodecs.BOOL, RequestOpenCasePayload::mainHand,
            RequestOpenCasePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(RequestOpenCasePayload payload, ServerPlayer player) {
        InteractionHand hand = payload.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        PendingRewardManager.handleOpenRequest(player, payload.caseId(), hand, false);
    }
}
