package com.cs2cases.logic;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.component.CS2ItemAttributes;
import com.cs2cases.config.CaseDefinition;
import com.cs2cases.config.CaseManager;
import com.cs2cases.network.StartCaseRollPayload;
import com.cs2cases.platform.Services;
import com.cs2cases.rarity.CS2Rarity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-authoritative case opening & anti-dupe / anti-loss pending reward manager.
 * Items are consumed immediately upon roll initiation, and rewards are guaranteed to be
 * delivered either when the animation completes, on early close, on disconnect, or on timeout.
 */
public final class PendingRewardManager {
    private static final long TIMEOUT_MS = 18_000L;

    public record PendingReward(
            UUID rollId,
            UUID playerId,
            String caseId,
            String caseDisplayName,
            CS2Rarity rarity,
            CS2ItemAttributes attributes,
            int totalQuantity,
            List<ItemStack> stacks,
            long createdAtMs
    ) {
    }

    private static final Map<UUID, PendingReward> PENDING_BY_PLAYER = new ConcurrentHashMap<>();

    private PendingRewardManager() {
    }

    public static boolean handleOpenRequest(ServerPlayer player, String caseId, InteractionHand hand, boolean freeAdminTest) {
        if (player == null) {
            return false;
        }
        // If player had an unclaimed previous roll, grant it safely first so nothing is lost.
        claimPendingForPlayer(player, null);

        Optional<CaseDefinition> defOpt = CaseManager.getServerCase(caseId);
        if (defOpt.isEmpty()) {
            player.sendSystemMessage(Component.translatable("message.cs2cases.case_not_found", caseId).withStyle(ChatFormatting.RED));
            return false;
        }
        CaseDefinition caseDef = defOpt.get();
        if (caseDef.entries().isEmpty()) {
            player.sendSystemMessage(Component.translatable("message.cs2cases.case_empty", caseDef.displayName()).withStyle(ChatFormatting.RED));
            return false;
        }

        if (!freeAdminTest && !player.isCreative()) {
            if (!consumeCaseAndKey(player, caseDef, hand)) {
                return false;
            }
        } else if (!freeAdminTest && player.isCreative()) {
            // In creative mode, still validate key requirement unless OP bypassed via command; don't consume items.
            if (caseDef.requiresKey() && findMatchingKeySlot(player.getInventory(), caseDef) < 0 && !player.hasPermissions(2)) {
                player.sendSystemMessage(Component.translatable("message.cs2cases.missing_key", caseDef.effectiveKeyDisplayName())
                        .withStyle(ChatFormatting.RED));
                return false;
            }
        }

        CaseRoller.RollOutcome outcome = CaseRoller.rollCase(caseDef);
        UUID rollId = UUID.randomUUID();
        PendingReward pending = new PendingReward(
                rollId,
                player.getUUID(),
                caseDef.id(),
                caseDef.displayName(),
                outcome.winningEntry().rarity(),
                outcome.attributes(),
                outcome.quantity(),
                outcome.rewardStacks(),
                System.currentTimeMillis()
        );
        PENDING_BY_PLAYER.put(player.getUUID(), pending);

        StartCaseRollPayload payload = new StartCaseRollPayload(
                rollId,
                caseDef.id(),
                caseDef.displayName(),
                caseDef.accentColor(),
                outcome.strip(),
                outcome.winIndex(),
                outcome.landingOffset(),
                outcome.attributes(),
                outcome.quantity()
        );
        Services.PLATFORM.sendToPlayer(player, payload);
        return true;
    }

    private static boolean consumeCaseAndKey(ServerPlayer player, CaseDefinition caseDef, InteractionHand preferredHand) {
        Inventory inv = player.getInventory();

        // 1. Locate case item (prefer held hand first)
        ItemStack handStack = preferredHand != null ? player.getItemInHand(preferredHand) : ItemStack.EMPTY;
        boolean useHandCase = isMatchingCase(handStack, caseDef.id());
        int caseSlot = useHandCase ? -1 : findMatchingCaseSlot(inv, caseDef.id());
        if (!useHandCase && caseSlot < 0) {
            player.sendSystemMessage(Component.translatable("message.cs2cases.missing_case", caseDef.displayName())
                    .withStyle(ChatFormatting.RED));
            return false;
        }

        // 2. Locate key item if required
        int keySlot = -1;
        if (caseDef.requiresKey()) {
            keySlot = findMatchingKeySlot(inv, caseDef);
            if (keySlot < 0) {
                player.sendSystemMessage(Component.translatable("message.cs2cases.missing_key", caseDef.effectiveKeyDisplayName())
                        .withStyle(ChatFormatting.RED));
                return false;
            }
        }

        // 3. Consume both atomically
        if (useHandCase) {
            handStack.shrink(1);
        } else {
            inv.getItem(caseSlot).shrink(1);
        }
        if (keySlot >= 0) {
            inv.getItem(keySlot).shrink(1);
        }
        inv.setChanged();
        player.inventoryMenu.broadcastChanges();
        return true;
    }

    public static boolean hasRequiredKey(Inventory inv, CaseDefinition caseDef) {
        if (!caseDef.requiresKey()) {
            return true;
        }
        return findMatchingKeySlot(inv, caseDef) >= 0;
    }

    public static boolean hasCase(Inventory inv, String caseId) {
        return findMatchingCaseSlot(inv, caseId) >= 0;
    }

    private static boolean isMatchingCase(ItemStack stack, String caseId) {
        if (stack.isEmpty() || !stack.is(CS2CasesCommon.WEAPON_CASE_ITEM.get())) {
            return false;
        }
        String stackCaseId = CS2CasesCommon.getCaseId(stack);
        return stackCaseId.equals(caseId);
    }

    private static int findMatchingCaseSlot(Inventory inv, String caseId) {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (isMatchingCase(inv.getItem(i), caseId)) {
                return i;
            }
        }
        return -1;
    }

    private static int findMatchingKeySlot(Inventory inv, CaseDefinition caseDef) {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (CS2CasesCommon.matchesKey(inv.getItem(i), caseDef)) {
                return i;
            }
        }
        return -1;
    }

    public static void claimPendingForPlayer(ServerPlayer player, UUID expectedRollId) {
        if (player == null) {
            return;
        }
        PendingReward pending = PENDING_BY_PLAYER.get(player.getUUID());
        if (pending == null) {
            return;
        }
        if (expectedRollId != null && !pending.rollId().equals(expectedRollId)) {
            return;
        }
        PendingReward removed = PENDING_BY_PLAYER.remove(player.getUUID());
        if (removed != null) {
            deliverReward(player, removed);
        }
    }

    public static void onPlayerLogout(ServerPlayer player) {
        claimPendingForPlayer(player, null);
    }

    public static void onServerTick(MinecraftServer server) {
        if (PENDING_BY_PLAYER.isEmpty() || server.getTickCount() % 20 != 0) {
            return;
        }
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, PendingReward>> it = PENDING_BY_PLAYER.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, PendingReward> entry = it.next();
            PendingReward pending = entry.getValue();
            if (now - pending.createdAtMs() >= TIMEOUT_MS) {
                ServerPlayer player = server.getPlayerList().getPlayer(pending.playerId());
                it.remove();
                if (player != null) {
                    deliverReward(player, pending);
                }
            }
        }
    }

    public static void clearAll() {
        PENDING_BY_PLAYER.clear();
    }

    private static void deliverReward(ServerPlayer player, PendingReward reward) {
        ItemStack primaryDisplay = reward.stacks().isEmpty() ? ItemStack.EMPTY : reward.stacks().get(0).copy();
        for (ItemStack stack : reward.stacks()) {
            ItemStack toGive = stack.copy();
            if (!player.getInventory().add(toGive)) {
                player.drop(toGive, false);
            }
        }
        player.inventoryMenu.broadcastChanges();

        if (!primaryDisplay.isEmpty()) {
            MutableComponent itemName = Component.empty();
            if (reward.rarity().isGold()) {
                itemName.append(Component.literal("★ ").withColor(CS2Rarity.EXCEEDINGLY_RARE.getRgbColor()));
            }
            if (reward.attributes().statTrak()) {
                itemName.append(Component.literal("StatTrak™ ").withColor(CS2ItemAttributes.STATTRAK_COLOR));
            }
            itemName.append(primaryDisplay.getHoverName().copy().withColor(reward.rarity().getRgbColor()));
            if (reward.totalQuantity() > 1) {
                itemName.append(Component.literal(" x" + reward.totalQuantity()).withStyle(ChatFormatting.WHITE));
            }

            player.sendSystemMessage(Component.translatable("message.cs2cases.unboxed", itemName));
        }
    }
}
