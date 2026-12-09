package com.cs2cases.client;

import com.cs2cases.client.screen.CaseOpeningScreen;
import com.cs2cases.client.screen.CasePreviewScreen;
import com.cs2cases.network.StartCaseRollPayload;
import com.cs2cases.platform.ClientBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;

public final class CS2CasesClientCommon {

    private CS2CasesClientCommon() {
    }

    public static void init() {
        ClientBridge.register(new ClientBridge.Handler() {
            @Override
            public void openCasePreview(String caseId, InteractionHand hand) {
                Minecraft mc = Minecraft.getInstance();
                mc.execute(() -> mc.setScreen(new CasePreviewScreen(caseId, hand)));
            }

            @Override
            public void openCaseRoll(StartCaseRollPayload payload) {
                Minecraft mc = Minecraft.getInstance();
                mc.execute(() -> mc.setScreen(new CaseOpeningScreen(payload)));
            }

            @Override
            public void onCasesSynced() {
                Minecraft mc = Minecraft.getInstance();
                mc.execute(() -> {
                    if (mc.screen instanceof CasePreviewScreen preview) {
                        preview.refreshCaseData();
                    }
                });
            }
        });
    }
}
