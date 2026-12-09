package com.cs2cases.logic;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.config.SurvivalConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetComponentsFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

import java.util.Set;

/**
 * Injects CS2 Weapon Cases and Keys into vanilla dungeon & structure treasure chests
 * using 100% standard Minecraft 1.21.1 LootPool + SetComponentsFunction (zero Mixins).
 */
public final class SurvivalLootHelper {
    private static final Set<String> TARGET_CHEST_PATHS = Set.of(
            "chests/simple_dungeon",
            "chests/abandoned_mineshaft",
            "chests/desert_pyramid",
            "chests/jungle_temple",
            "chests/stronghold_corridor",
            "chests/stronghold_crossing",
            "chests/bastion_treasure",
            "chests/end_city_treasure",
            "chests/ancient_city",
            "chests/nether_bridge",
            "chests/shipwreck_treasure",
            "chests/woodland_mansion",
            "chests/buried_treasure"
    );

    private SurvivalLootHelper() {
    }

    public static boolean isTargetTreasureChest(ResourceLocation lootTableId) {
        if (lootTableId == null || !SurvivalConfig.get().enableChestLoot()) {
            return false;
        }
        return "minecraft".equals(lootTableId.getNamespace()) && TARGET_CHEST_PATHS.contains(lootTableId.getPath());
    }

    public static LootPool.Builder createCaseChestPool() {
        float chance = (float) SurvivalConfig.get().chestCaseChance();
        return LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1.0f))
                .when(LootItemRandomChanceCondition.randomChance(chance))
                .add(LootItem.lootTableItem(CS2CasesCommon.WEAPON_CASE_ITEM.get())
                        .setWeight(60)
                        .apply(SetComponentsFunction.setComponent(
                                CS2CasesCommon.CASE_ID_COMPONENT.get(), "classic_weapon_case"
                        )))
                .add(LootItem.lootTableItem(CS2CasesCommon.WEAPON_CASE_ITEM.get())
                        .setWeight(40)
                        .apply(SetComponentsFunction.setComponent(
                                CS2CasesCommon.CASE_ID_COMPONENT.get(), "adventurer_supply_case"
                        )));
    }

    public static LootPool.Builder createKeyChestPool() {
        float chance = (float) SurvivalConfig.get().chestKeyChance();
        return LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1.0f))
                .when(LootItemRandomChanceCondition.randomChance(chance))
                .add(LootItem.lootTableItem(CS2CasesCommon.CASE_KEY_ITEM.get())
                        .setWeight(55)
                        .apply(SetComponentsFunction.setComponent(
                                CS2CasesCommon.KEY_ID_COMPONENT.get(), "classic_weapon_case_key"
                        )))
                .add(LootItem.lootTableItem(CS2CasesCommon.CASE_KEY_ITEM.get())
                        .setWeight(45)
                        .apply(SetComponentsFunction.setComponent(
                                CS2CasesCommon.KEY_ID_COMPONENT.get(), CS2CasesCommon.UNIVERSAL_KEY_ID
                        )));
    }
}
