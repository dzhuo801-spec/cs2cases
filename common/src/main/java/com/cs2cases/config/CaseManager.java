package com.cs2cases.config;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.network.SyncCasesPayload;
import com.cs2cases.platform.ClientBridge;
import com.cs2cases.platform.Services;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Manages CS2 Case definitions from both datapacks (data/<ns>/cs2cases/*.json)
 * and server config overrides (config/cs2cases/cases/*.json), plus runtime sync to clients.
 */
public final class CaseManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String DATAPACK_FOLDER = "cs2cases";

    private static final Map<String, CaseDefinition> SERVER_CASES = new LinkedHashMap<>();
    private static final Map<String, CaseDefinition> CLIENT_CASES = new LinkedHashMap<>();

    private CaseManager() {
    }

    public static String sanitizeId(String raw) {
        if (raw == null || raw.isBlank()) {
            return "custom_case";
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-') {
                sb.append(c);
            } else if (c == ' ' || c == '.') {
                sb.append('_');
            }
        }
        String cleaned = sb.toString();
        return cleaned.isEmpty() ? "custom_case" : cleaned;
    }

    public static Path getCasesConfigDir() {
        return Services.PLATFORM.getConfigDir().resolve(CS2CasesCommon.MOD_ID).resolve("cases");
    }

    /**
     * Loads datapack cases first, then overlays config/cs2cases/cases/*.json overrides.
     */
    public static synchronized void loadAll(ResourceManager resourceManager, HolderLookup.Provider registries) {
        SurvivalConfig.loadOrCreate();
        Map<String, CaseDefinition> loaded = new LinkedHashMap<>();
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, registries);

        // 1. Load from datapacks (data/<namespace>/cs2cases/*.json)
        if (resourceManager != null) {
            Map<ResourceLocation, Resource> resources = resourceManager.listResources(
                    DATAPACK_FOLDER,
                    loc -> loc.getPath().endsWith(".json")
            );
            for (Map.Entry<ResourceLocation, Resource> entry : resources.entrySet()) {
                ResourceLocation loc = entry.getKey();
                try (Reader reader = entry.getValue().openAsReader()) {
                    JsonElement json = JsonParser.parseReader(reader);
                    parseCaseResilient(json, ops, loc.toString()).ifPresent(def -> loaded.put(def.id(), def));
                } catch (Exception e) {
                    CS2CasesCommon.LOGGER.error("Failed to load datapack case {}: {}", loc, e.getMessage());
                }
            }
        }

        // 2. Load from config/cs2cases/cases/*.json (overrides datapacks)
        Path configDir = getCasesConfigDir();
        try {
            Files.createDirectories(configDir);
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(configDir, "*.json")) {
                for (Path file : stream) {
                    try {
                        String content = Files.readString(file, StandardCharsets.UTF_8);
                        JsonElement json = JsonParser.parseString(content);
                        parseCaseResilient(json, ops, file.getFileName().toString())
                                .ifPresent(def -> loaded.put(def.id(), def));
                    } catch (Exception e) {
                        CS2CasesCommon.LOGGER.error("Failed to load config case {}: {}", file, e.getMessage());
                    }
                }
            }
        } catch (IOException e) {
            CS2CasesCommon.LOGGER.error("Failed to read cases config directory {}: {}", configDir, e.getMessage());
        }

        SERVER_CASES.clear();
        SERVER_CASES.putAll(loaded);
        CS2CasesCommon.LOGGER.info("Loaded {} CS2 case definitions.", SERVER_CASES.size());
    }

    /**
     * Resilient JSON parser: if one modded item entry fails to decode (e.g. a mod was removed),
     * logs a warning and preserves all remaining valid entries in the case.
     */
    public static Optional<CaseDefinition> parseCaseResilient(
            JsonElement json,
            RegistryOps<JsonElement> ops,
            String sourceName
    ) {
        if (json == null || !json.isJsonObject()) {
            CS2CasesCommon.LOGGER.warn("Ignoring invalid case JSON {} (not a JSON object)", sourceName);
            return Optional.empty();
        }
        // Fast path: full codec decode
        DataResult<CaseDefinition> fullResult = CaseDefinition.CODEC.parse(ops, json);
        if (fullResult.result().isPresent()) {
            return fullResult.result();
        }

        // Resilient fallback: decode metadata and parse each entry individually
        JsonObject obj = json.getAsJsonObject();
        String id = obj.has("id") ? obj.get("id").getAsString() : sourceName.replace(".json", "");
        String displayName = obj.has("display_name") ? obj.get("display_name").getAsString() : id;
        String description = obj.has("description") ? obj.get("description").getAsString() : "";
        int accentColor = obj.has("accent_color") ? obj.get("accent_color").getAsInt() : 0xE5A93B;
        boolean requiresKey = !obj.has("requires_key") || obj.get("requires_key").getAsBoolean();
        String requiredKeyId = obj.has("required_key_id") ? obj.get("required_key_id").getAsString() : "";
        String keyDisplayName = obj.has("key_display_name") ? obj.get("key_display_name").getAsString() : "";
        boolean allowUniversalKey = !obj.has("allow_universal_key") || obj.get("allow_universal_key").getAsBoolean();
        double mobDropChance = obj.has("mob_drop_chance") ? obj.get("mob_drop_chance").getAsDouble() : 0.03;
        double bossDropChance = obj.has("boss_drop_chance") ? obj.get("boss_drop_chance").getAsDouble() : 0.50;
        double keyMobDropChance = obj.has("key_mob_drop_chance") ? obj.get("key_mob_drop_chance").getAsDouble() : 0.015;

        List<CaseEntry> parsedEntries = new ArrayList<>();
        if (obj.has("entries") && obj.get("entries").isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray("entries");
            for (int i = 0; i < arr.size(); i++) {
                JsonElement elem = arr.get(i);
                DataResult<CaseEntry> entryResult = CaseEntry.CODEC.parse(ops, elem);
                int idx = i;
                entryResult.resultOrPartial(err -> CS2CasesCommon.LOGGER.warn(
                        "Skipping invalid entry #{} in case {} ({}): {}", idx, id, sourceName, err
                )).ifPresent(parsedEntries::add);
            }
        }
        return Optional.of(new CaseDefinition(
                id, displayName, description, accentColor,
                requiresKey, requiredKeyId, keyDisplayName,
                allowUniversalKey, mobDropChance, bossDropChance, keyMobDropChance,
                parsedEntries
        ));
    }

    /**
     * Saves a case definition to config/cs2cases/cases/<id>.json, updates memory registry,
     * and broadcasts the updated registry to all online players.
     */
    public static synchronized boolean saveCaseToDisk(CaseDefinition def, MinecraftServer server) {
        if (def == null || server == null) {
            return false;
        }
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, server.registryAccess());
        DataResult<JsonElement> encoded = CaseDefinition.CODEC.encodeStart(ops, def);
        Optional<JsonElement> jsonOpt = encoded.resultOrPartial(err ->
                CS2CasesCommon.LOGGER.error("Failed to encode case {}: {}", def.id(), err));
        if (jsonOpt.isEmpty()) {
            return false;
        }

        Path dir = getCasesConfigDir();
        Path file = dir.resolve(def.id() + ".json");
        try {
            Files.createDirectories(dir);
            Files.writeString(file, GSON.toJson(jsonOpt.get()), StandardCharsets.UTF_8);
            SERVER_CASES.put(def.id(), def);
            syncToAll(server);
            CS2CasesCommon.LOGGER.info("Saved CS2 case '{}' ({} entries) to {}", def.id(), def.entries().size(), file);
            return true;
        } catch (IOException e) {
            CS2CasesCommon.LOGGER.error("Failed to write case file {}: {}", file, e.getMessage());
            return false;
        }
    }

    public static synchronized boolean deleteCase(String caseId, MinecraftServer server) {
        String id = sanitizeId(caseId);
        SERVER_CASES.remove(id);
        Path file = getCasesConfigDir().resolve(id + ".json");
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            CS2CasesCommon.LOGGER.warn("Could not delete case file {}: {}", file, e.getMessage());
        }
        if (server != null) {
            syncToAll(server);
        }
        return true;
    }

    public static synchronized void reloadFromDisk(MinecraftServer server) {
        if (server == null) {
            return;
        }
        loadAll(server.getResourceManager(), server.registryAccess());
        syncToAll(server);
    }

    public static synchronized void syncToPlayer(ServerPlayer player) {
        Services.PLATFORM.sendToPlayer(player, new SyncCasesPayload(new ArrayList<>(SERVER_CASES.values())));
    }

    public static synchronized void syncToAll(MinecraftServer server) {
        Services.PLATFORM.sendToAllPlayers(server, new SyncCasesPayload(new ArrayList<>(SERVER_CASES.values())));
    }

    public static synchronized void applyClientSync(List<CaseDefinition> syncedCases) {
        CLIENT_CASES.clear();
        for (CaseDefinition def : syncedCases) {
            CLIENT_CASES.put(def.id(), def);
        }
        ClientBridge.onCasesSynced();
    }

    public static synchronized Optional<CaseDefinition> getServerCase(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(SERVER_CASES.get(sanitizeId(id)));
    }

    public static synchronized Optional<CaseDefinition> getClientCase(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        CaseDefinition def = CLIENT_CASES.get(sanitizeId(id));
        if (def == null) {
            def = SERVER_CASES.get(sanitizeId(id));
        }
        return Optional.ofNullable(def);
    }

    public static synchronized Optional<CaseDefinition> getCase(String id, boolean clientSide) {
        return clientSide ? getClientCase(id) : getServerCase(id);
    }

    public static synchronized Collection<CaseDefinition> getAllServerCases() {
        return Collections.unmodifiableList(new ArrayList<>(SERVER_CASES.values()));
    }

    public static synchronized Collection<CaseDefinition> getAllClientCases() {
        if (!CLIENT_CASES.isEmpty()) {
            return Collections.unmodifiableList(new ArrayList<>(CLIENT_CASES.values()));
        }
        return Collections.unmodifiableList(new ArrayList<>(SERVER_CASES.values()));
    }

    public static synchronized Optional<CaseDefinition> findCaseByKeyId(String keyId, boolean clientSide) {
        if (keyId == null || keyId.isBlank()) {
            return Optional.empty();
        }
        String sanitized = sanitizeId(keyId);
        Collection<CaseDefinition> pool = clientSide ? getAllClientCases() : getAllServerCases();
        for (CaseDefinition def : pool) {
            if (def.requiresKey() && def.effectiveKeyId().equals(sanitized)) {
                return Optional.of(def);
            }
        }
        return Optional.empty();
    }
}
