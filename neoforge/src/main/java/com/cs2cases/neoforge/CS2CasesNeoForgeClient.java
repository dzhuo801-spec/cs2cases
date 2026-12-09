package com.cs2cases.neoforge;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.client.CS2CasesClientCommon;
import com.cs2cases.client.screen.CaseEditorScreen;
import com.cs2cases.client.tooltip.CS2TooltipHelper;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

public final class CS2CasesNeoForgeClient {

    private CS2CasesNeoForgeClient() {
    }

    @EventBusSubscriber(modid = CS2CasesCommon.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModEvents {
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(CS2CasesClientCommon::init);
        }

        @SubscribeEvent
        public static void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
            event.register(CS2CasesCommon.CASE_EDITOR_MENU.get(), CaseEditorScreen::new);
        }
    }

    @EventBusSubscriber(modid = CS2CasesCommon.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static final class GameEvents {
        @SubscribeEvent
        public static void onItemTooltip(ItemTooltipEvent event) {
            CS2TooltipHelper.appendCS2Tooltip(event.getItemStack(), event.getToolTip());
        }
    }
}
