package com.cs2cases.command;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.config.CaseDefinition;
import com.cs2cases.config.CaseManager;
import com.cs2cases.logic.PendingRewardManager;
import com.cs2cases.platform.Services;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;
import java.util.Optional;

public final class CS2CasesCommands {
    private static final SuggestionProvider<CommandSourceStack> CASE_ID_SUGGESTIONS = (context, builder) ->
            SharedSuggestionProvider.suggest(
                    CaseManager.getAllServerCases().stream().map(CaseDefinition::id),
                    builder
            );

    private static final SuggestionProvider<CommandSourceStack> KEY_ID_SUGGESTIONS = (context, builder) -> {
        var ids = new java.util.ArrayList<String>();
        ids.add(CS2CasesCommon.UNIVERSAL_KEY_ID);
        for (CaseDefinition def : CaseManager.getAllServerCases()) {
            ids.add(def.id());
        }
        return SharedSuggestionProvider.suggest(ids, builder);
    };

    private CS2CasesCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("cs2cases")
                .then(Commands.literal("list")
                        .executes(ctx -> listCases(ctx.getSource())))
                .then(Commands.literal("reload")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> reloadCases(ctx.getSource())))
                .then(Commands.literal("editor")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> openEditor(ctx.getSource(), ""))
                        .then(Commands.argument("case_id", StringArgumentType.word())
                                .suggests(CASE_ID_SUGGESTIONS)
                                .executes(ctx -> openEditor(ctx.getSource(), StringArgumentType.getString(ctx, "case_id")))))
                .then(Commands.literal("open")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("case_id", StringArgumentType.word())
                                .suggests(CASE_ID_SUGGESTIONS)
                                .executes(ctx -> adminOpenCase(ctx.getSource(), StringArgumentType.getString(ctx, "case_id")))))
                .then(Commands.literal("give")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("case")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .then(Commands.argument("case_id", StringArgumentType.word())
                                                .suggests(CASE_ID_SUGGESTIONS)
                                                .executes(ctx -> giveCase(
                                                        ctx.getSource(),
                                                        EntityArgument.getPlayers(ctx, "targets"),
                                                        StringArgumentType.getString(ctx, "case_id"),
                                                        1
                                                ))
                                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                                                        .executes(ctx -> giveCase(
                                                                ctx.getSource(),
                                                                EntityArgument.getPlayers(ctx, "targets"),
                                                                StringArgumentType.getString(ctx, "case_id"),
                                                                IntegerArgumentType.getInteger(ctx, "count")
                                                        ))))))
                        .then(Commands.literal("key")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .then(Commands.argument("case_or_key_id", StringArgumentType.word())
                                                .suggests(KEY_ID_SUGGESTIONS)
                                                .executes(ctx -> giveKey(
                                                        ctx.getSource(),
                                                        EntityArgument.getPlayers(ctx, "targets"),
                                                        StringArgumentType.getString(ctx, "case_or_key_id"),
                                                        1
                                                ))
                                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                                                        .executes(ctx -> giveKey(
                                                                ctx.getSource(),
                                                                EntityArgument.getPlayers(ctx, "targets"),
                                                                StringArgumentType.getString(ctx, "case_or_key_id"),
                                                                IntegerArgumentType.getInteger(ctx, "count")
                                                        ))))))));
    }

    private static int listCases(CommandSourceStack source) {
        Collection<CaseDefinition> cases = CaseManager.getAllServerCases();
        if (cases.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("message.cs2cases.list_empty").withStyle(ChatFormatting.YELLOW), false);
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("message.cs2cases.list_header", cases.size()).withStyle(ChatFormatting.GOLD), false);
        for (CaseDefinition def : cases) {
            String keyInfo = def.requiresKey() ? ("Key: " + def.effectiveKeyId()) : "No Key";
            source.sendSuccess(() -> Component.literal(" - ")
                    .append(Component.literal(def.id()).withStyle(ChatFormatting.AQUA))
                    .append(Component.literal(" (" + def.displayName() + ") ").withColor(def.accentColor()))
                    .append(Component.literal("[" + def.entries().size() + " items | " + keyInfo + "]").withStyle(ChatFormatting.GRAY)), false);
        }
        return cases.size();
    }

    private static int reloadCases(CommandSourceStack source) {
        CaseManager.reloadFromDisk(source.getServer());
        int count = CaseManager.getAllServerCases().size();
        source.sendSuccess(() -> Component.translatable("message.cs2cases.reloaded", count).withStyle(ChatFormatting.GREEN), true);
        return count;
    }

    private static int openEditor(CommandSourceStack source, String caseId) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.translatable("message.cs2cases.player_only"));
            return 0;
        }
        CaseManager.syncToPlayer(player);
        Services.PLATFORM.openCaseEditorMenu(player, caseId);
        return 1;
    }

    private static int adminOpenCase(CommandSourceStack source, String caseId) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.translatable("message.cs2cases.player_only"));
            return 0;
        }
        boolean started = PendingRewardManager.handleOpenRequest(player, caseId, InteractionHand.MAIN_HAND, true);
        return started ? 1 : 0;
    }

    private static int giveCase(CommandSourceStack source, Collection<ServerPlayer> targets, String caseId, int count) {
        Optional<CaseDefinition> defOpt = CaseManager.getServerCase(caseId);
        if (defOpt.isEmpty()) {
            source.sendFailure(Component.translatable("message.cs2cases.case_not_found", caseId));
            return 0;
        }
        CaseDefinition def = defOpt.get();
        for (ServerPlayer player : targets) {
            ItemStack stack = CS2CasesCommon.createCaseStack(def.id(), count);
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
            player.inventoryMenu.broadcastChanges();
        }
        source.sendSuccess(() -> Component.translatable("message.cs2cases.gave_case", count, def.displayName(), targets.size())
                .withStyle(ChatFormatting.GREEN), true);
        return targets.size();
    }

    private static int giveKey(CommandSourceStack source, Collection<ServerPlayer> targets, String caseOrKeyId, int count) {
        String keyId = CaseManager.sanitizeId(caseOrKeyId);
        String keyName = keyId;
        Optional<CaseDefinition> byCase = CaseManager.getServerCase(caseOrKeyId);
        if (byCase.isPresent()) {
            CaseDefinition def = byCase.get();
            if (!def.requiresKey()) {
                source.sendFailure(Component.translatable("message.cs2cases.case_no_key", def.displayName()));
                return 0;
            }
            keyId = def.effectiveKeyId();
            keyName = def.effectiveKeyDisplayName();
        }
        for (ServerPlayer player : targets) {
            ItemStack stack = CS2CasesCommon.createKeyStack(keyId, count);
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
            player.inventoryMenu.broadcastChanges();
        }
        String finalKeyName = keyName;
        source.sendSuccess(() -> Component.translatable("message.cs2cases.gave_key", count, finalKeyName, targets.size())
                .withStyle(ChatFormatting.GREEN), true);
        return targets.size();
    }
}
