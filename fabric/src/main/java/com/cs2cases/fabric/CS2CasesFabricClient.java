package com.cs2cases.fabric;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.client.CS2CasesClientCommon;
import com.cs2cases.client.screen.CaseEditorScreen;
import com.cs2cases.client.tooltip.CS2TooltipHelper;
import com.cs2cases.network.StartCaseRollPayload;
import com.cs2cases.network.SyncCasesPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screens.MenuScreens;

public class CS2CasesFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        CS2CasesClientCommon.init();
        FabricPlatformHelper.setClientPacketSender(ClientPlayNetworking::send);

        MenuScreens.register(CS2CasesCommon.CASE_EDITOR_MENU.get(), CaseEditorScreen::new);

        ClientPlayNetworking.registerGlobalReceiver(SyncCasesPayload.TYPE,
                (payload, ctx) -> ctx.client().execute(() -> SyncCasesPayload.handleClient(payload)));
        ClientPlayNetworking.registerGlobalReceiver(StartCaseRollPayload.TYPE,
                (payload, ctx) -> ctx.client().execute(() -> StartCaseRollPayload.handleClient(payload)));

        ItemTooltipCallback.EVENT.register((stack, context, type, lines) ->
                CS2TooltipHelper.appendCS2Tooltip(stack, lines));
    }
}
