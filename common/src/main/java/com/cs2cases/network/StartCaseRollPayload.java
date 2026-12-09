package com.cs2cases.network;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.component.CS2ItemAttributes;
import com.cs2cases.logic.CaseRoller;
import com.cs2cases.platform.ClientBridge;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record StartCaseRollPayload(
        UUID rollId,
        String caseId,
        String caseDisplayName,
        int accentColor,
        List<CaseRoller.RollCard> strip,
        int winIndex,
        float landingOffset,
        CS2ItemAttributes winAttributes,
        int winQuantity
) implements CustomPacketPayload {
    public static final Type<StartCaseRollPayload> TYPE = new Type<>(CS2CasesCommon.id("start_case_roll"));

    public static final StreamCodec<RegistryFriendlyByteBuf, StartCaseRollPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public StartCaseRollPayload decode(RegistryFriendlyByteBuf buf) {
            UUID rollId = UUIDUtil.STREAM_CODEC.decode(buf);
            String caseId = ByteBufCodecs.STRING_UTF8.decode(buf);
            String caseDisplayName = ByteBufCodecs.STRING_UTF8.decode(buf);
            int accentColor = ByteBufCodecs.INT.decode(buf);
            int count = ByteBufCodecs.VAR_INT.decode(buf);
            List<CaseRoller.RollCard> strip = new ArrayList<>(Math.max(0, count));
            for (int i = 0; i < count; i++) {
                strip.add(CaseRoller.RollCard.STREAM_CODEC.decode(buf));
            }
            int winIndex = ByteBufCodecs.VAR_INT.decode(buf);
            float landingOffset = ByteBufCodecs.FLOAT.decode(buf);
            CS2ItemAttributes attrs = CS2ItemAttributes.STREAM_CODEC.decode(buf);
            int winQty = ByteBufCodecs.VAR_INT.decode(buf);
            return new StartCaseRollPayload(rollId, caseId, caseDisplayName, accentColor, strip, winIndex, landingOffset, attrs, winQty);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, StartCaseRollPayload value) {
            UUIDUtil.STREAM_CODEC.encode(buf, value.rollId);
            ByteBufCodecs.STRING_UTF8.encode(buf, value.caseId);
            ByteBufCodecs.STRING_UTF8.encode(buf, value.caseDisplayName);
            ByteBufCodecs.INT.encode(buf, value.accentColor);
            ByteBufCodecs.VAR_INT.encode(buf, value.strip.size());
            for (CaseRoller.RollCard card : value.strip) {
                CaseRoller.RollCard.STREAM_CODEC.encode(buf, card);
            }
            ByteBufCodecs.VAR_INT.encode(buf, value.winIndex);
            ByteBufCodecs.FLOAT.encode(buf, value.landingOffset);
            CS2ItemAttributes.STREAM_CODEC.encode(buf, value.winAttributes);
            ByteBufCodecs.VAR_INT.encode(buf, value.winQuantity);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(StartCaseRollPayload payload) {
        ClientBridge.openCaseRoll(payload);
    }
}
