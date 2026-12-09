package com.cs2cases;

import com.cs2cases.component.CS2ItemAttributes;
import com.cs2cases.config.CaseDefinition;
import com.cs2cases.config.CaseManager;
import com.cs2cases.menu.CaseEditorMenu;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Supplier;

public final class CS2CasesCommon {
    public static final String MOD_ID = "cs2cases";
    public static final String UNIVERSAL_KEY_ID = "universal";
    public static final Logger LOGGER = LoggerFactory.getLogger("CS2Cases");

    public static Supplier<DataComponentType<String>> CASE_ID_COMPONENT;
    public static Supplier<DataComponentType<String>> KEY_ID_COMPONENT;
    public static Supplier<DataComponentType<CS2ItemAttributes>> CS2_ATTRIBUTES_COMPONENT;

    public static Supplier<Item> WEAPON_CASE_ITEM;
    public static Supplier<Item> CASE_KEY_ITEM;

    public static Supplier<MenuType<CaseEditorMenu>> CASE_EDITOR_MENU;

    public static Supplier<SoundEvent> SOUND_CASE_UNLOCK;
    public static Supplier<SoundEvent> SOUND_ROLLER_TICK;
    public static Supplier<SoundEvent> SOUND_REVEAL_COMMON;
    public static Supplier<SoundEvent> SOUND_REVEAL_RARE;
    public static Supplier<SoundEvent> SOUND_REVEAL_COVERT;
    public static Supplier<SoundEvent> SOUND_REVEAL_GOLD;

    private CS2CasesCommon() {
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public static ItemStack createCaseStack(String caseId, int count) {
        ItemStack stack = new ItemStack(WEAPON_CASE_ITEM.get(), Math.max(1, count));
        if (caseId != null && !caseId.isBlank()) {
            stack.set(CASE_ID_COMPONENT.get(), CaseManager.sanitizeId(caseId));
        }
        return stack;
    }

    public static ItemStack createKeyStack(String keyId, int count) {
        ItemStack stack = new ItemStack(CASE_KEY_ITEM.get(), Math.max(1, count));
        if (keyId != null && !keyId.isBlank()) {
            stack.set(KEY_ID_COMPONENT.get(), CaseManager.sanitizeId(keyId));
        }
        return stack;
    }

    public static String getCaseId(ItemStack stack) {
        if (stack == null || stack.isEmpty() || CASE_ID_COMPONENT == null) {
            return "";
        }
        String value = stack.get(CASE_ID_COMPONENT.get());
        return value != null ? value : "";
    }

    public static String getKeyId(ItemStack stack) {
        if (stack == null || stack.isEmpty() || KEY_ID_COMPONENT == null) {
            return "";
        }
        String value = stack.get(KEY_ID_COMPONENT.get());
        return value != null ? value : "";
    }

    public static CS2ItemAttributes getAttributes(ItemStack stack) {
        if (stack == null || stack.isEmpty() || CS2_ATTRIBUTES_COMPONENT == null) {
            return null;
        }
        return stack.get(CS2_ATTRIBUTES_COMPONENT.get());
    }

    public static boolean matchesKey(ItemStack stack, CaseDefinition caseDef) {
        if (caseDef == null || !caseDef.requiresKey()) {
            return true;
        }
        if (stack == null || stack.isEmpty() || !stack.is(CASE_KEY_ITEM.get())) {
            return false;
        }
        String keyId = getKeyId(stack);
        if (keyId.isEmpty()) {
            return false;
        }
        // Crafted / survival Universal Key unlocks any case with allowUniversalKey enabled
        if (UNIVERSAL_KEY_ID.equals(keyId)
                && caseDef.allowUniversalKey()
                && com.cs2cases.config.SurvivalConfig.get().enableUniversalKey()) {
            return true;
        }
        String required = caseDef.effectiveKeyId();
        return keyId.equals(required);
    }

    public static ItemStack createUniversalKeyStack(int count) {
        return createKeyStack(UNIVERSAL_KEY_ID, count);
    }
}
