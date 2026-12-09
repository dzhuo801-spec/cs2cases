package com.cs2cases.platform;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Path;

public interface IPlatformHelper {

    String getPlatformName();

    Path getConfigDir();

    boolean isDevelopmentEnvironment();

    void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);

    void sendToAllPlayers(MinecraftServer server, CustomPacketPayload payload);

    void sendToServer(CustomPacketPayload payload);

    void openCaseEditorMenu(ServerPlayer player, String initialCaseId);
}
