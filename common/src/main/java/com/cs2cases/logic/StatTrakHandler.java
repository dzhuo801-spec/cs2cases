package com.cs2cases.logic;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.component.CS2ItemAttributes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Tracks confirmed kills on any vanilla or modded item carrying a StatTrak™ DataComponent.
 */
public final class StatTrakHandler {

    private StatTrakHandler() {
    }

    public static void onEntityKilled(Entity killer, LivingEntity victim) {
        if (!(killer instanceof ServerPlayer player) || victim == null) {
            return;
        }
        if (victim == player) {
            return;
        }

        if (tryIncrement(player.getMainHandItem())) {
            player.inventoryMenu.broadcastChanges();
            return;
        }
        if (tryIncrement(player.getOffhandItem())) {
            player.inventoryMenu.broadcastChanges();
        }
    }

    public static boolean tryIncrement(ItemStack stack) {
        if (stack == null || stack.isEmpty() || CS2CasesCommon.CS2_ATTRIBUTES_COMPONENT == null) {
            return false;
        }
        CS2ItemAttributes attrs = stack.get(CS2CasesCommon.CS2_ATTRIBUTES_COMPONENT.get());
        if (attrs == null || !attrs.statTrak()) {
            return false;
        }
        stack.set(CS2CasesCommon.CS2_ATTRIBUTES_COMPONENT.get(), attrs.withIncrementedKills());
        return true;
    }
}
