package com.cs2cases.network;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.logic.PendingRewardManager;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

public record ClaimRewardPayload(UUID rollId) implements CustomPacketPayload {
    public static final Type<ClaimRewardPayload> TYPE = new Type<>(CS2CasesCommon.id("claim_reward"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ClaimRewardPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, ClaimRewardPayload::rollId,
            ClaimRewardPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(ClaimRewardPayload payload, ServerPlayer player) {
        PendingRewardManager.claimPendingForPlayer(player, payload.rollId());
    }
}
