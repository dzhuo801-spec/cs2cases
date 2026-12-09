package com.cs2cases.neoforge;

import com.cs2cases.menu.CaseEditorMenu;
import com.cs2cases.platform.IPlatformHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.network.PacketDistributor;

import java.nio.file.Path;

public class NeoForgePlatformHelper implements IPlatformHelper {

    @Override
    public String getPlatformName() {
        return "NeoForge";
    }

    @Override
    public Path getConfigDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public boolean isDevelopmentEnvironment() {
        return !FMLEnvironment.production;
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        if (player != null) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    @Override
    public void sendToAllPlayers(MinecraftServer server, CustomPacketPayload payload) {
        if (server != null) {
            PacketDistributor.sendToAllPlayers(payload);
        }
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        PacketDistributor.sendToServer(payload);
    }

    @Override
    public void openCaseEditorMenu(ServerPlayer player, String initialCaseId) {
        final String caseId = initialCaseId == null ? "" : initialCaseId;
        player.openMenu(
                new SimpleMenuProvider(
                        (syncId, inv, p) -> new CaseEditorMenu(syncId, inv, caseId),
                        Component.translatable("screen.cs2cases.editor.title")
                ),
                buf -> buf.writeUtf(caseId)
        );
    }
}
