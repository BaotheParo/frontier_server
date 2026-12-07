package com.frontier.core.discord;

import com.frontier.core.config.FrontierConfig;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;

import java.util.logging.Logger;

/**
 * Embedded Discord bot with mandatory [DISCORD-DRY-RUN] mode when DISCORD_TOKEN is empty/placeholder.
 */
public final class EmbeddedJdaBot {

    private final FrontierConfig config;
    private final Logger logger;
    private JDA jda;
    private boolean dryRun;

    public EmbeddedJdaBot(FrontierConfig config, Logger logger) {
        this.config = config;
        this.logger = logger;
    }

    public void start() {
        if (config.isDiscordDryRun()) {
            this.dryRun = true;
            logger.info("[DISCORD-DRY-RUN] Token is blank or placeholder. Discord bot running in offline dry-run mode.");
            return;
        }
        try {
            this.jda = JDABuilder.createDefault(config.discordToken()).build();
            this.dryRun = false;
            logger.info("EmbeddedJdaBot started in LIVE mode (guild=" + config.discordGuildId() + ").");
        } catch (Exception ex) {
            this.dryRun = true;
            logger.warning("[DISCORD-DRY-RUN] Failed to connect JDA (" + ex.getMessage() + "), falling back to dry-run.");
        }
    }

    public void sendFeedMessage(String title, String body) {
        if (dryRun || jda == null) {
            logger.info("[DISCORD-DRY-RUN] Feed | " + title + " -> " + body);
            return;
        }
        String channelId = config.discordFeedChannelId();
        if (channelId == null || channelId.isBlank() || channelId.equals("000000000000000000")) {
            logger.info("[DISCORD-DRY-RUN] No feed_channel_id configured | " + title + " -> " + body);
            return;
        }
        TextChannel channel = jda.getTextChannelById(channelId);
        if (channel != null) {
            channel.sendMessage("**" + title + "**\n" + body).queue();
        }
    }

    public boolean isDryRun() {
        return dryRun;
    }

    public String statusLabel() {
        return dryRun ? "DRY-RUN" : "LIVE";
    }

    public void shutdown() {
        if (jda != null) {
            jda.shutdownNow();
            jda = null;
        }
    }
}
