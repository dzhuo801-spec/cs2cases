package com.cs2cases.config;

import com.cs2cases.CS2CasesCommon;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.cs2cases.platform.Services;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Global survival gameplay settings stored at config/cs2cases/survival.json.
 * Automatically created on first run so singleplayer users and server admins can tune rates freely.
 */
public record SurvivalConfig(
        boolean enableMobDrops,
        boolean requirePlayerKill,
        double lootingBonusPerLevel,
        double bossHealthThreshold,
        boolean enableChestLoot,
        double chestCaseChance,
        double chestKeyChance,
        boolean enableUniversalKey
) {
    public static final SurvivalConfig DEFAULT = new SurvivalConfig(
            true,
            true,
            0.25,
            120.0,
            true,
            0.22,
            0.16,
            true
    );

    public static final Codec<SurvivalConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("enable_mob_drops", true).forGetter(SurvivalConfig::enableMobDrops),
            Codec.BOOL.optionalFieldOf("require_player_kill", true).forGetter(SurvivalConfig::requirePlayerKill),
            Codec.DOUBLE.optionalFieldOf("looting_bonus_per_level", 0.25).forGetter(SurvivalConfig::lootingBonusPerLevel),
            Codec.DOUBLE.optionalFieldOf("boss_health_threshold", 120.0).forGetter(SurvivalConfig::bossHealthThreshold),
            Codec.BOOL.optionalFieldOf("enable_chest_loot", true).forGetter(SurvivalConfig::enableChestLoot),
            Codec.DOUBLE.optionalFieldOf("chest_case_chance", 0.22).forGetter(SurvivalConfig::chestCaseChance),
            Codec.DOUBLE.optionalFieldOf("chest_key_chance", 0.16).forGetter(SurvivalConfig::chestKeyChance),
            Codec.BOOL.optionalFieldOf("enable_universal_key", true).forGetter(SurvivalConfig::enableUniversalKey)
    ).apply(instance, SurvivalConfig::new));

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static volatile SurvivalConfig current = DEFAULT;

    public SurvivalConfig {
        lootingBonusPerLevel = Math.max(0.0, Math.min(5.0, Double.isFinite(lootingBonusPerLevel) ? lootingBonusPerLevel : 0.25));
        bossHealthThreshold = Math.max(20.0, Double.isFinite(bossHealthThreshold) ? bossHealthThreshold : 120.0);
        chestCaseChance = Math.max(0.0, Math.min(1.0, Double.isFinite(chestCaseChance) ? chestCaseChance : 0.22));
        chestKeyChance = Math.max(0.0, Math.min(1.0, Double.isFinite(chestKeyChance) ? chestKeyChance : 0.16));
    }

    public static SurvivalConfig get() {
        return current;
    }

    public static Path getConfigPath() {
        return Services.PLATFORM.getConfigDir().resolve(CS2CasesCommon.MOD_ID).resolve("survival.json");
    }

    public static synchronized void loadOrCreate() {
        Path file = getConfigPath();
        try {
            Files.createDirectories(file.getParent());
            if (!Files.exists(file)) {
                save(DEFAULT);
                current = DEFAULT;
                return;
            }
            String content = Files.readString(file, StandardCharsets.UTF_8);
            JsonElement json = JsonParser.parseString(content);
            current = CODEC.parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(err -> CS2CasesCommon.LOGGER.warn("Invalid survival.json, using defaults: {}", err))
                    .orElse(DEFAULT);
        } catch (Exception e) {
            CS2CasesCommon.LOGGER.error("Failed to load survival.json: {}", e.getMessage());
            current = DEFAULT;
        }
    }

    public static synchronized void save(SurvivalConfig config) {
        Path file = getConfigPath();
        try {
            Files.createDirectories(file.getParent());
            CODEC.encodeStart(JsonOps.INSTANCE, config).result().ifPresent(json -> {
                try {
                    Files.writeString(file, GSON.toJson(json), StandardCharsets.UTF_8);
                } catch (IOException ex) {
                    CS2CasesCommon.LOGGER.error("Failed to write survival.json: {}", ex.getMessage());
                }
            });
        } catch (IOException e) {
            CS2CasesCommon.LOGGER.error("Failed to create config directory for survival.json: {}", e.getMessage());
        }
    }
}
