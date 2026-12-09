package com.cs2cases.logic;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.config.CaseDefinition;
import com.cs2cases.config.CaseManager;
import com.cs2cases.config.SurvivalConfig;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * Handles survival-mode weapon case & key drops from hostile mobs and bosses
 * (supports both vanilla entities and modded monsters/bosses automatically).
 */
public final class SurvivalDropHandler {
    private static final Random RNG = new Random();

    private SurvivalDropHandler() {
    }

    public static void onLivingDeath(LivingEntity victim, DamageSource source) {
        if (victim == null || !(victim.level() instanceof ServerLevel level)) {
            return;
        }
        SurvivalConfig cfg = SurvivalConfig.get();
        if (!cfg.enableMobDrops()) {
            return;
        }

        boolean boss = isBossEntity(victim, cfg);
        boolean hostile = boss || (victim instanceof Enemy);
        if (!hostile) {
            return;
        }

        Player killer = resolvePlayerKiller(victim, source);
        if (cfg.requirePlayerKill() && killer == null) {
            return;
        }

        int lootingLevel = killer != null ? getLootingLevel(level, killer.getMainHandItem()) : 0;
        double lootingMult = 1.0 + (lootingLevel * cfg.lootingBonusPerLevel());

        List<ItemStack> drops = computeDrops(CaseManager.getAllServerCases(), boss, lootingMult, RNG);
        for (ItemStack drop : drops) {
            if (!drop.isEmpty()) {
                ItemEntity entity = new ItemEntity(level, victim.getX(), victim.getY() + 0.3, victim.getZ(), drop);
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
            }
        }
    }

    /**
     * Pure drop calculation separated for unit testing.
     */
    public static List<ItemStack> computeDrops(
            Collection<CaseDefinition> cases,
            boolean isBoss,
            double lootingMultiplier,
            Random rng
    ) {
        if (cases == null || cases.isEmpty()) {
            return List.of();
        }
        List<CaseDefinition> shuffled = new ArrayList<>(cases);
        Collections.shuffle(shuffled, rng);

        List<ItemStack> result = new ArrayList<>();

        // 1. Roll at most 1 weapon case drop per kill (keeps survival loot clean even with many cases)
        for (CaseDefinition def : shuffled) {
            if (def.entries().isEmpty()) {
                continue;
            }
            double baseChance = isBoss ? def.bossDropChance() : def.mobDropChance();
            if (baseChance <= 0.0) {
                continue;
            }
            double effectiveChance = Math.min(1.0, baseChance * lootingMultiplier);
            if (rng.nextDouble() < effectiveChance) {
                result.add(CS2CasesCommon.createCaseStack(def.id(), 1));
                break;
            }
        }

        // 2. Roll at most 1 key drop per kill
        Collections.shuffle(shuffled, rng);
        for (CaseDefinition def : shuffled) {
            if (!def.requiresKey() || def.keyMobDropChance() <= 0.0) {
                continue;
            }
            double baseKeyChance = isBoss ? Math.min(0.75, def.keyMobDropChance() * 5.0) : def.keyMobDropChance();
            double effectiveKeyChance = Math.min(1.0, baseKeyChance * lootingMultiplier);
            if (rng.nextDouble() < effectiveKeyChance) {
                result.add(CS2CasesCommon.createKeyStack(def.effectiveKeyId(), 1));
                break;
            }
        }

        return result;
    }

    public static boolean isBossEntity(LivingEntity entity, SurvivalConfig cfg) {
        EntityType<?> type = entity.getType();
        if (type == EntityType.ENDER_DRAGON
                || type == EntityType.WITHER
                || type == EntityType.WARDEN
                || type == EntityType.ELDER_GUARDIAN) {
            return true;
        }
        return entity.getMaxHealth() >= cfg.bossHealthThreshold();
    }

    private static Player resolvePlayerKiller(LivingEntity victim, DamageSource source) {
        if (source != null && source.getEntity() instanceof Player p) {
            return p;
        }
        if (victim.getKillCredit() instanceof Player p) {
            return p;
        }
        return null;
    }

    private static int getLootingLevel(ServerLevel level, ItemStack weapon) {
        if (weapon == null || weapon.isEmpty()) {
            return 0;
        }
        try {
            Optional<Holder.Reference<Enchantment>> looting = level.registryAccess()
                    .lookupOrThrow(Registries.ENCHANTMENT)
                    .get(Enchantments.LOOTING);
            return looting.map(h -> EnchantmentHelper.getItemEnchantmentLevel(h, weapon)).orElse(0);
        } catch (Exception e) {
            return 0;
        }
    }
}
