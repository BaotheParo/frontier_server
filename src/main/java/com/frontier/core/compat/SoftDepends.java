package com.frontier.core.compat;

import org.bukkit.Bukkit;
import org.bukkit.plugin.PluginManager;

/**
 * Soft-dependency capability probes to prevent startup crashes when optional plugins are absent.
 */
public final class SoftDepends {

    private final boolean vault;
    private final boolean floodgate;
    private final boolean geyser;
    private final boolean mythicMobs;
    private final boolean simpleVoiceChat;

    public SoftDepends() {
        PluginManager pm = Bukkit.getPluginManager();
        this.vault = pm.isPluginEnabled("Vault");
        this.floodgate = pm.isPluginEnabled("floodgate");
        this.geyser = pm.isPluginEnabled("Geyser-Spigot");
        this.mythicMobs = pm.isPluginEnabled("MythicMobs");
        this.simpleVoiceChat = pm.isPluginEnabled("voicechat");
    }

    public boolean hasVault() {
        return vault;
    }

    public boolean hasFloodgate() {
        return floodgate;
    }

    public boolean hasGeyser() {
        return geyser;
    }

    public boolean hasMythicMobs() {
        return mythicMobs;
    }

    public boolean hasSimpleVoiceChat() {
        return simpleVoiceChat;
    }

    public String summary() {
        return String.format(
                "Vault=%s, Floodgate=%s, Geyser=%s, MythicMobs=%s, SimpleVoiceChat=%s",
                vault, floodgate, geyser, mythicMobs, simpleVoiceChat
        );
    }
}
