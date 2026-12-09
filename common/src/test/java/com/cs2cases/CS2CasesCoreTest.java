package com.cs2cases;

import com.cs2cases.component.CS2ItemAttributes;
import com.cs2cases.config.CaseDefinition;
import com.cs2cases.config.CaseEntry;
import com.cs2cases.config.CaseManager;
import com.cs2cases.logic.CaseRoller;
import com.cs2cases.logic.SurvivalDropHandler;
import com.cs2cases.rarity.CS2Rarity;
import com.cs2cases.rarity.CS2WearGrade;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class CS2CasesCoreTest {

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void testWearGradeBoundaries() {
        assertEquals(CS2WearGrade.FACTORY_NEW, CS2WearGrade.fromFloat(0.00f));
        assertEquals(CS2WearGrade.FACTORY_NEW, CS2WearGrade.fromFloat(0.06999f));
        assertEquals(CS2WearGrade.MINIMAL_WEAR, CS2WearGrade.fromFloat(0.07f));
        assertEquals(CS2WearGrade.MINIMAL_WEAR, CS2WearGrade.fromFloat(0.1499f));
        assertEquals(CS2WearGrade.FIELD_TESTED, CS2WearGrade.fromFloat(0.15f));
        assertEquals(CS2WearGrade.WELL_WORN, CS2WearGrade.fromFloat(0.38f));
        assertEquals(CS2WearGrade.BATTLE_SCARRED, CS2WearGrade.fromFloat(0.45f));
        assertEquals(CS2WearGrade.BATTLE_SCARRED, CS2WearGrade.fromFloat(1.00f));
        assertEquals(CS2WearGrade.FACTORY_NEW, CS2WearGrade.fromFloat(-0.5f));
        assertEquals(CS2WearGrade.BATTLE_SCARRED, CS2WearGrade.fromFloat(5.0f));
    }

    @Test
    void testStatTrakIncrementAndImmutability() {
        CS2ItemAttributes st = new CS2ItemAttributes(CS2Rarity.COVERT, true, 0.01234567f, 0, true, 0, "Test Case");
        assertEquals("0.01234567", st.formattedFloat());
        assertEquals(CS2WearGrade.FACTORY_NEW, st.wearGrade());

        CS2ItemAttributes after1 = st.withIncrementedKills();
        assertEquals(0, st.statTrakKills());
        assertEquals(1, after1.statTrakKills());
        assertEquals(2, after1.withIncrementedKills().statTrakKills());

        CS2ItemAttributes nonSt = new CS2ItemAttributes(CS2Rarity.MIL_SPEC, false, 0f, 0, false, 0, "Test Case");
        assertSame(nonSt, nonSt.withIncrementedKills());
    }

    @Test
    void testSanitizeId() {
        assertEquals("classic_weapon_case", CaseManager.sanitizeId("  Classic Weapon.Case!  "));
        assertEquals("vip-2026_case", CaseManager.sanitizeId("VIP-2026 Case"));
        assertEquals("custom_case", CaseManager.sanitizeId("   "));
        assertEquals("custom_case", CaseManager.sanitizeId(null));
    }

    @Test
    void testWeightedRollerDistributionAndBounds() {
        CaseEntry common = new CaseEntry(new ItemStack(Items.IRON_SWORD), 1, 1, 80.0, CS2Rarity.MIL_SPEC, true, 0.0f, 1.0f, 0.0);
        CaseEntry rare = new CaseEntry(new ItemStack(Items.DIAMOND), 4, 12, 19.0, CS2Rarity.RESTRICTED, false, 0.0f, 0.0f, 0.0);
        CaseEntry gold = new CaseEntry(new ItemStack(Items.ELYTRA), 1, 1, 1.0, CS2Rarity.EXCEEDINGLY_RARE, true, 0.0f, 0.07f, 1.0);

        CaseDefinition def = new CaseDefinition(
                "unit_test_case", "Unit Test Case", "", 0xFFD700,
                true, "unit_key", "Unit Key",
                true, 0.05, 0.60, 0.02,
                List.of(common, rare, gold)
        );
        assertEquals(100.0, def.totalWeight(), 1e-6);
        assertEquals(80.0, def.probabilityPercent(common), 1e-6);
        assertEquals(1.0, def.probabilityPercent(gold), 1e-6);

        Random rng = new Random(42L);
        int commonHits = 0;
        int rareHits = 0;
        int goldHits = 0;
        int trials = 20_000;

        for (int i = 0; i < trials; i++) {
            CaseEntry picked = CaseRoller.pickWeighted(def.entries(), rng);
            if (picked == common) commonHits++;
            else if (picked == rare) rareHits++;
            else if (picked == gold) goldHits++;

            int qty = CaseRoller.rollQuantity(picked, rng);
            assertTrue(qty >= picked.minCount() && qty <= picked.maxCount());
        }

        assertEquals(0.80, commonHits / (double) trials, 0.015);
        assertEquals(0.19, rareHits / (double) trials, 0.015);
        assertEquals(0.01, goldHits / (double) trials, 0.005);

        CS2ItemAttributes goldAttrs = CaseRoller.rollAttributes(gold, def.displayName(), rng);
        assertTrue(goldAttrs.hasWear());
        assertTrue(goldAttrs.wearFloat() >= 0.0f && goldAttrs.wearFloat() <= 0.07f);
        assertEquals(CS2WearGrade.FACTORY_NEW, goldAttrs.wearGrade());
        assertTrue(goldAttrs.statTrak());

        CaseRoller.RollOutcome outcome = CaseRoller.rollCase(def, rng);
        assertEquals(CaseRoller.DEFAULT_STRIP_LENGTH, outcome.strip().size());
        assertEquals(CaseRoller.DEFAULT_WIN_INDEX, outcome.winIndex());
        assertTrue(outcome.landingOffset() >= -0.42f && outcome.landingOffset() <= 0.42f);
        assertFalse(outcome.rewardStacks().isEmpty());
    }

    @Test
    void testSurvivalDropRatesClampingAndZeroDrop() {
        CaseEntry entry = new CaseEntry(new ItemStack(Items.DIAMOND), 1, 1, 10.0, CS2Rarity.MIL_SPEC, false, 0f, 0f, 0.0);
        CaseDefinition zeroDrop = new CaseDefinition(
                "no_drop", "No Drop", "", 0xFFFFFF,
                false, "", "",
                true, 0.0, 0.0, 0.0,
                List.of(entry)
        );
        List<ItemStack> drops = SurvivalDropHandler.computeDrops(List.of(zeroDrop), true, 2.0, new Random(1L));
        assertTrue(drops.isEmpty());

        CaseDefinition clamped = new CaseDefinition(
                "clamped", "Clamped", "", 0xFFFFFF,
                true, "k", "K",
                true, -5.0, 9.0, 2.0,
                List.of(entry)
        );
        assertEquals(0.0, clamped.mobDropChance(), 1e-9);
        assertEquals(1.0, clamped.bossDropChance(), 1e-9);
        assertEquals(1.0, clamped.keyMobDropChance(), 1e-9);
    }
}
