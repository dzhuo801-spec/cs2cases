package com.cs2cases.neoforge;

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
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(CS2CasesCommon.MOD_ID)
public class CS2CasesNeoForge {

    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, CS2CasesCommon.MOD_ID);
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(CS2CasesCommon.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, CS2CasesCommon.MOD_ID);
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, CS2CasesCommon.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CS2CasesCommon.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> CASE_ID_COMPONENT =
            DATA_COMPONENTS.registerComponentType("case_id", builder -> builder
                    .persistent(Codec.STRING)
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> KEY_ID_COMPONENT =
            DATA_COMPONENTS.registerComponentType("key_id", builder -> builder
                    .persistent(Codec.STRING)
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CS2ItemAttributes>> CS2_ATTRIBUTES_COMPONENT =
            DATA_COMPONENTS.registerComponentType("cs2_attributes", builder -> builder
                    .persistent(CS2ItemAttributes.CODEC)
                    .networkSynchronized(CS2ItemAttributes.STREAM_CODEC));

    public static final DeferredItem<Item> WEAPON_CASE_ITEM = ITEMS.register("weapon_case",
            () -> new WeaponCaseItem(new Item.Properties().stacksTo(64)));

    public static final DeferredItem<Item> CASE_KEY_ITEM = ITEMS.register("case_key",
            () -> new CaseKeyItem(new Item.Properties().stacksTo(64)));

    public static final DeferredHolder<MenuType<?>, MenuType<CaseEditorMenu>> CASE_EDITOR_MENU =
            MENUS.register("case_editor", () -> IMenuTypeExtension.create(
                    (windowId, inv, buf) -> new CaseEditorMenu(windowId, inv, buf.readUtf())
            ));

    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_CASE_UNLOCK = registerSound("case_unlock");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_ROLLER_TICK = registerSound("roller_tick");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_REVEAL_COMMON = registerSound("reveal_common");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_REVEAL_RARE = registerSound("reveal_rare");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_REVEAL_COVERT = registerSound("reveal_covert");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_REVEAL_GOLD = registerSound("reveal_gold");

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB = CREATIVE_TABS.register("main", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.cs2cases.main"))
                    .icon(() -> new ItemStack(WEAPON_CASE_ITEM.get()))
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

    public CS2CasesNeoForge(IEventBus modEventBus) {
        SurvivalConfig.loadOrCreate();
        DATA_COMPONENTS.register(modEventBus);
        ITEMS.register(modEventBus);
        MENUS.register(modEventBus);
        SOUNDS.register(modEventBus);
        CREATIVE_TABS.register(modEventBus);

        CS2CasesCommon.CASE_ID_COMPONENT = CASE_ID_COMPONENT;
        CS2CasesCommon.KEY_ID_COMPONENT = KEY_ID_COMPONENT;
        CS2CasesCommon.CS2_ATTRIBUTES_COMPONENT = CS2_ATTRIBUTES_COMPONENT;
        CS2CasesCommon.WEAPON_CASE_ITEM = WEAPON_CASE_ITEM;
        CS2CasesCommon.CASE_KEY_ITEM = CASE_KEY_ITEM;
        CS2CasesCommon.CASE_EDITOR_MENU = CASE_EDITOR_MENU;
        CS2CasesCommon.SOUND_CASE_UNLOCK = SOUND_CASE_UNLOCK;
        CS2CasesCommon.SOUND_ROLLER_TICK = SOUND_ROLLER_TICK;
        CS2CasesCommon.SOUND_REVEAL_COMMON = SOUND_REVEAL_COMMON;
        CS2CasesCommon.SOUND_REVEAL_RARE = SOUND_REVEAL_RARE;
        CS2CasesCommon.SOUND_REVEAL_COVERT = SOUND_REVEAL_COVERT;
        CS2CasesCommon.SOUND_REVEAL_GOLD = SOUND_REVEAL_GOLD;

        modEventBus.addListener(this::registerPayloads);

        NeoForge.EVENT_BUS.addListener(this::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(this::onServerStarted);
        NeoForge.EVENT_BUS.addListener(this::onServerStopping);
        NeoForge.EVENT_BUS.addListener(this::onDatapackSync);
        NeoForge.EVENT_BUS.addListener(this::onPlayerLogout);
        NeoForge.EVENT_BUS.addListener(this::onServerTick);
        NeoForge.EVENT_BUS.addListener(this::onLivingDeath);
        NeoForge.EVENT_BUS.addListener(this::onLootTableLoad);

        CS2CasesCommon.LOGGER.info("CS2 Cases initialized on NeoForge!");
    }

    private static DeferredHolder<SoundEvent, SoundEvent> registerSound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(CS2CasesCommon.id(name)));
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");

        // S2C
        registrar.playToClient(SyncCasesPayload.TYPE, SyncCasesPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> SyncCasesPayload.handleClient(payload)));
        registrar.playToClient(StartCaseRollPayload.TYPE, StartCaseRollPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> StartCaseRollPayload.handleClient(payload)));

        // C2S
        registrar.playToServer(RequestOpenCasePayload.TYPE, RequestOpenCasePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) {
                        RequestOpenCasePayload.handleServer(payload, sp);
                    }
                }));
        registrar.playToServer(ClaimRewardPayload.TYPE, ClaimRewardPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) {
                        ClaimRewardPayload.handleServer(payload, sp);
                    }
                }));
        registrar.playToServer(SaveCaseDefinitionPayload.TYPE, SaveCaseDefinitionPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) {
                        SaveCaseDefinitionPayload.handleServer(payload, sp);
                    }
                }));
        registrar.playToServer(DeleteCaseDefinitionPayload.TYPE, DeleteCaseDefinitionPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) {
                        DeleteCaseDefinitionPayload.handleServer(payload, sp);
                    }
                }));
        registrar.playToServer(GiveCaseItemPayload.TYPE, GiveCaseItemPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) {
                        GiveCaseItemPayload.handleServer(payload, sp);
                    }
                }));
        registrar.playToServer(OpenEditorRequestPayload.TYPE, OpenEditorRequestPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) {
                        OpenEditorRequestPayload.handleServer(payload, sp);
                    }
                }));
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        CS2CasesCommands.register(event.getDispatcher());
    }

    private void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        CaseManager.loadAll(server.getResourceManager(), server.registryAccess());
    }

    private void onServerStopping(ServerStoppingEvent event) {
        PendingRewardManager.clearAll();
    }

    private void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() != null) {
            CaseManager.syncToPlayer(event.getPlayer());
        } else {
            MinecraftServer server = event.getPlayerList().getServer();
            CaseManager.loadAll(server.getResourceManager(), server.registryAccess());
            CaseManager.syncToAll(server);
        }
    }

    private void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            PendingRewardManager.onPlayerLogout(sp);
        }
    }

    private void onServerTick(ServerTickEvent.Post event) {
        PendingRewardManager.onServerTick(event.getServer());
    }

    private void onLivingDeath(LivingDeathEvent event) {
        if (event.getSource() != null && event.getSource().getEntity() != null) {
            StatTrakHandler.onEntityKilled(event.getSource().getEntity(), event.getEntity());
        }
        SurvivalDropHandler.onLivingDeath(event.getEntity(), event.getSource());
    }

    private void onLootTableLoad(LootTableLoadEvent event) {
        if (SurvivalLootHelper.isTargetTreasureChest(event.getName())) {
            event.getTable().addPool(SurvivalLootHelper.createCaseChestPool().build());
            event.getTable().addPool(SurvivalLootHelper.createKeyChestPool().build());
        }
    }
}
