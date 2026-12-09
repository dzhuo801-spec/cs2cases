package com.cs2cases.fabric;

import com.cs2cases.menu.CaseEditorMenu;
import com.cs2cases.platform.IPlatformHelper;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

import java.nio.file.Path;
import java.util.function.Consumer;

public class FabricPlatformHelper implements IPlatformHelper {
    private static Consumer<CustomPacketPayload> clientPacketSender;

    public static void setClientPacketSender(Consumer<CustomPacketPayload> sender) {
        clientPacketSender = sender;
    }

    @Override
    public String getPlatformName() {
        return "Fabric";
    }

    @Override
    public Path getConfigDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public boolean isDevelopmentEnvironment() {
        return FabricLoader.getInstance().isDevelopmentEnvironment();
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        if (player != null) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    @Override
    public void sendToAllPlayers(MinecraftServer server, CustomPacketPayload payload) {
        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        if (clientPacketSender != null) {
            clientPacketSender.accept(payload);
        }
    }

    @Override
    public void openCaseEditorMenu(ServerPlayer player, String initialCaseId) {
        final String caseId = initialCaseId == null ? "" : initialCaseId;
        player.openMenu(new ExtendedScreenHandlerFactory<String>() {
            @Override
            public String getScreenOpeningData(ServerPlayer p) {
                return caseId;
            }

            @Override
            public Component getDisplayName() {
                return Component.translatable("screen.cs2cases.editor.title");
            }

            @Override
            public AbstractContainerMenu createMenu(int syncId, Inventory inv, Player p) {
                return new CaseEditorMenu(syncId, inv, caseId);
            }
        });
    }
}
