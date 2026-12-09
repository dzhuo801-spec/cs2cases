package com.cs2cases.network;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.config.CaseDefinition;
import com.cs2cases.config.CaseManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

public record SyncCasesPayload(List<CaseDefinition> cases) implements CustomPacketPayload {
    public static final Type<SyncCasesPayload> TYPE = new Type<>(CS2CasesCommon.id("sync_cases"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncCasesPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public SyncCasesPayload decode(RegistryFriendlyByteBuf buf) {
            int size = ByteBufCodecs.VAR_INT.decode(buf);
            List<CaseDefinition> list = new ArrayList<>(Math.max(0, size));
            for (int i = 0; i < size; i++) {
                list.add(CaseDefinition.STREAM_CODEC.decode(buf));
            }
            return new SyncCasesPayload(list);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, SyncCasesPayload value) {
            ByteBufCodecs.VAR_INT.encode(buf, value.cases.size());
            for (CaseDefinition def : value.cases) {
                CaseDefinition.STREAM_CODEC.encode(buf, def);
            }
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(SyncCasesPayload payload) {
        CaseManager.applyClientSync(payload.cases());
    }
}
