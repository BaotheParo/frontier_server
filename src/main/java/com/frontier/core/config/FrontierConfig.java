package com.frontier.core.config;

import com.frontier.core.persistence.StorageDialect;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * Immutable typed configuration loaded from config.yml and overridden by .env / OS env vars.
 */
public record FrontierConfig(
        String centerWorld,
        double centerX,
        double centerZ,
        double greenRadius,
        double yellowRadius,
        double redRadius,
        StorageDialect storageDialect,
        String databaseFile,
        int databasePoolSize,
        long startingXu,
        long startingGlory,
        String discordToken,
        String discordGuildId,
        String discordFeedChannelId,
        String dailySummaryTime
) {

    public FrontierConfig(
            String centerWorld,
            double centerX,
            double centerZ,
            double greenRadius,
            double yellowRadius,
            double redRadius,
            String databaseFile,
            int databasePoolSize,
            long startingXu,
            long startingGlory,
            String discordToken,
            String discordGuildId,
            String discordFeedChannelId,
            String dailySummaryTime
    ) {
        this(
                centerWorld,
                centerX,
                centerZ,
                greenRadius,
                yellowRadius,
                redRadius,
                StorageDialect.SQLITE,
                databaseFile,
                databasePoolSize,
                startingXu,
                startingGlory,
                discordToken,
                discordGuildId,
                discordFeedChannelId,
                dailySummaryTime
        );
    }

    public static FrontierConfig load(FileConfiguration cfg, EnvLoader env) {
        String token = env.resolve("DISCORD_TOKEN", cfg.getString("discord.token", ""));
        String guildId = env.resolve("GUILD_ID", cfg.getString("discord.guild_id", ""));
        String feedChannelId = env.resolve("DISCORD_FEED_CHANNEL_ID", cfg.getString("discord.feed_channel_id", ""));
        String rawDialect = cfg.getString("storage.dialect");
        StorageDialect dialect = (rawDialect == null || rawDialect.isBlank())
                ? StorageDialect.SQLITE
                : StorageDialect.fromString(rawDialect);

        return new FrontierConfig(
                cfg.getString("zone.center.world", "world"),
                cfg.getDouble("zone.center.x", 0.0),
                cfg.getDouble("zone.center.z", 0.0),
                cfg.getDouble("zone.radii.green", 350.0),
                cfg.getDouble("zone.radii.yellow", 900.0),
                cfg.getDouble("zone.radii.red", 1600.0),
                dialect,
                cfg.getString("database.file", "frontier-core.db"),
                Math.max(1, cfg.getInt("database.pool_size", 4)),
                Math.max(0L, cfg.getLong("economy.starting_xu", 500L)),
                Math.max(0L, cfg.getLong("economy.starting_glory", 0L)),
                token,
                guildId,
                feedChannelId,
                cfg.getString("discord.daily_summary_time", "23:30")
        );
    }

    public boolean isDiscordDryRun() {
        return discordToken == null || discordToken.isBlank() || discordToken.startsWith("CHANGE_ME");
    }
}
