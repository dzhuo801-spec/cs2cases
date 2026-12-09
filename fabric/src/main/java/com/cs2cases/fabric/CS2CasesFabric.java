package com.cs2cases.fabric;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.command.CS2CasesCommands;
import com.cs2cases.component.CS2ItemAttributes;
import com.cs2cases.config.CaseDefinition;
import com.cs2cases.config.CaseManager;
import com.cs2cases.config.SurvivalConfig;
import com.cs2cases.item.CaseKeyItem;
import com.cs2cases.item.WeaponCaseItem;
import com.cs2cases.logic.PendingRewardManager;
import com.cs2cases.logic.StatTrakHandler;
import com.cs2cases.logic.SurvivalDropHandler;
import com.cs2cases.logic.SurvivalLootHelper;
import com.cs2cases.menu.CaseEditorMenu;
import com.cs2cases.network.ClaimRewardPayload;
import com.cs2cases.network.DeleteCaseDefinitionPayload;
import com.cs2cases.network.GiveCaseItemPayload;
import com.cs2cases.network.OpenEditorRequestPayload;
import com.cs2cases.network.RequestOpenCasePayload;
import com.cs2cases.network.SaveCaseDefinitionPayload;
import com.cs2cases.network.StartCaseRollPayload;
import com.cs2cases.network.SyncCasesPayload;
import com.mojang.serialization.Codec;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class CS2CasesFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        SurvivalConfig.loadOrCreate();
        registerComponents();
        registerItems();
        registerMenus();
        registerSounds();
        registerCreativeTab();
        registerNetworking();
        registerEvents();
        CS2CasesCommon.LOGGER.info("CS2 Cases initialized on Fabric!");
    }

    private void registerComponents() {
        DataComponentType<String> caseId = Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                CS2CasesCommon.id("case_id"),
                DataComponentType.<String>builder()
                        .persistent(Codec.STRING)
                        .networkSynchronized(ByteBufCodecs.STRING_UTF8)
                        .build()
        );
        DataComponentType<String> keyId = Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                CS2CasesCommon.id("key_id"),
                DataComponentType.<String>builder()
                        .persistent(Codec.STRING)
                        .networkSynchronized(ByteBufCodecs.STRING_UTF8)
                        .build()
        );
        DataComponentType<CS2ItemAttributes> attrs = Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                CS2CasesCommon.id("cs2_attributes"),
                DataComponentType.<CS2ItemAttributes>builder()
                        .persistent(CS2ItemAttributes.CODEC)
                        .networkSynchronized(CS2ItemAttributes.STREAM_CODEC)
                        .build()
        );
        CS2CasesCommon.CASE_ID_COMPONENT = () -> caseId;
        CS2CasesCommon.KEY_ID_COMPONENT = () -> keyId;
        CS2CasesCommon.CS2_ATTRIBUTES_COMPONENT = () -> attrs;
    }

    private void registerItems() {
        Item weaponCase = Registry.register(
                BuiltInRegistries.ITEM,
                CS2CasesCommon.id("weapon_case"),
                new WeaponCaseItem(new Item.Properties().stacksTo(64))
        );
        Item caseKey = Registry.register(
                BuiltInRegistries.ITEM,
                CS2CasesCommon.id("case_key"),
                new CaseKeyItem(new Item.Properties().stacksTo(64))
        );
        CS2CasesCommon.WEAPON_CASE_ITEM = () -> weaponCase;
        CS2CasesCommon.CASE_KEY_ITEM = () -> caseKey;
    }

    private void registerMenus() {
        MenuType<CaseEditorMenu> editorMenu = Registry.register(
                BuiltInRegistries.MENU,
                CS2CasesCommon.id("case_editor"),
                new ExtendedScreenHandlerType<>(CaseEditorMenu::new, ByteBufCodecs.STRING_UTF8)
        );
        CS2CasesCommon.CASE_EDITOR_MENU = () -> editorMenu;
    }

    private void registerSounds() {
        SoundEvent unlock = registerSound("case_unlock");
        SoundEvent tick = registerSound("roller_tick");
        SoundEvent common = registerSound("reveal_common");
        SoundEvent rare = registerSound("reveal_rare");
        SoundEvent covert = registerSound("reveal_covert");
        SoundEvent gold = registerSound("reveal_gold");

        CS2CasesCommon.SOUND_CASE_UNLOCK = () -> unlock;
        CS2CasesCommon.SOUND_ROLLER_TICK = () -> tick;
        CS2CasesCommon.SOUND_REVEAL_COMMON = () -> common;
        CS2CasesCommon.SOUND_REVEAL_RARE = () -> rare;
        CS2CasesCommon.SOUND_REVEAL_COVERT = () -> covert;
        CS2CasesCommon.SOUND_REVEAL_GOLD = () -> gold;
    }

    private static SoundEvent registerSound(String name) {
        var id = CS2CasesCommon.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    private void registerCreativeTab() {
        Registry.register(
                BuiltInRegistries.CREATIVE_MODE_TAB,
                CS2CasesCommon.id("main"),
                FabricItemGroup.builder()
                        .title(Component.translatable("itemGroup.cs2cases.main"))
                        .icon(() -> new ItemStack(CS2CasesCommon.WEAPON_CASE_ITEM.get()))
                        .displayItems((params, output) -> {
                            output.accept(CS2CasesCommon.createUniversalKeyStack(1));
                            var cases = CaseManager.getAllClientCases();
                            if (cases.isEmpty()) {
                                output.accept(CS2CasesCommon.createCaseStack("classic_weapon_case", 1));
                                output.accept(CS2CasesCommon.createKeyStack("classic_weapon_case_key", 1));
                                output.accept(CS2CasesCommon.createCaseStack("adventurer_supply_case", 1));
                            } else {
                                for (CaseDefinition def : cases) {
                                    output.accept(CS2CasesCommon.createCaseStack(def.id(), 1));
                                    if (def.requiresKey()) {
                                        output.accept(CS2CasesCommon.createKeyStack(def.effectiveKeyId(), 1));
                                    }
                                }
                            }
                        })
                        .build()
        );
    }

    private void registerNetworking() {
        // S2C payload types
        PayloadTypeRegistry.playS2C().register(SyncCasesPayload.TYPE, SyncCasesPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(StartCaseRollPayload.TYPE, StartCaseRollPayload.STREAM_CODEC);

        // C2S payload types
        PayloadTypeRegistry.playC2S().register(RequestOpenCasePayload.TYPE, RequestOpenCasePayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(ClaimRewardPayload.TYPE, ClaimRewardPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(SaveCaseDefinitionPayload.TYPE, SaveCaseDefinitionPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(DeleteCaseDefinitionPayload.TYPE, DeleteCaseDefinitionPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(GiveCaseItemPayload.TYPE, GiveCaseItemPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(OpenEditorRequestPayload.TYPE, OpenEditorRequestPayload.STREAM_CODEC);

        // C2S server receivers
        ServerPlayNetworking.registerGlobalReceiver(RequestOpenCasePayload.TYPE,
                (payload, ctx) -> ctx.server().execute(() -> RequestOpenCasePayload.handleServer(payload, ctx.player())));
        ServerPlayNetworking.registerGlobalReceiver(ClaimRewardPayload.TYPE,
                (payload, ctx) -> ctx.server().execute(() -> ClaimRewardPayload.handleServer(payload, ctx.player())));
        ServerPlayNetworking.registerGlobalReceiver(SaveCaseDefinitionPayload.TYPE,
                (payload, ctx) -> ctx.server().execute(() -> SaveCaseDefinitionPayload.handleServer(payload, ctx.player())));
        ServerPlayNetworking.registerGlobalReceiver(DeleteCaseDefinitionPayload.TYPE,
                (payload, ctx) -> ctx.server().execute(() -> DeleteCaseDefinitionPayload.handleServer(payload, ctx.player())));
        ServerPlayNetworking.registerGlobalReceiver(GiveCaseItemPayload.TYPE,
                (payload, ctx) -> ctx.server().execute(() -> GiveCaseItemPayload.handleServer(payload, ctx.player())));
        ServerPlayNetworking.registerGlobalReceiver(OpenEditorRequestPayload.TYPE,
                (payload, ctx) -> ctx.server().execute(() -> OpenEditorRequestPayload.handleServer(payload, ctx.player())));
    }

    private void registerEvents() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                CS2CasesCommands.register(dispatcher));

        ServerLifecycleEvents.SERVER_STARTED.register(server ->
                CaseManager.loadAll(server.getResourceManager(), server.registryAccess()));

        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
            if (success) {
                CaseManager.loadAll(resourceManager, server.registryAccess());
                CaseManager.syncToAll(server);
            }
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> PendingRewardManager.clearAll());

        ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS.register((player, joined) ->
                CaseManager.syncToPlayer(player));

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                PendingRewardManager.onPlayerLogout(handler.getPlayer()));

        ServerTickEvents.END_SERVER_TICK.register(PendingRewardManager::onServerTick);

        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((world, entity, killedEntity) ->
                StatTrakHandler.onEntityKilled(entity, killedEntity));

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) ->
                SurvivalDropHandler.onLivingDeath(entity, damageSource));

        LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
            if (source.isBuiltin() && SurvivalLootHelper.isTargetTreasureChest(key.location())) {
                tableBuilder.withPool(SurvivalLootHelper.createCaseChestPool());
                tableBuilder.withPool(SurvivalLootHelper.createKeyChestPool());
            }
        });
    }
}
