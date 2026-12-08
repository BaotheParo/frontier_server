package com.frontier.core;

import com.frontier.core.command.FrontierDebugCommand;
import com.frontier.core.compat.SoftDepends;
import com.frontier.core.config.EnvLoader;
import com.frontier.core.config.FrontierConfig;
import com.frontier.core.config.MessageService;
import com.frontier.core.discord.EmbeddedJdaBot;
import com.frontier.core.economy.AccountService;
import com.frontier.core.item.ItemRegistry;
import com.frontier.core.persistence.AccountDao;
import com.frontier.core.persistence.SqliteAccountDao;
import com.frontier.core.persistence.StorageFactory;
import com.frontier.core.persistence.StorageProvider;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.nio.file.Path;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Bootstrap and dependency wiring for THE FRONTIER SMP (frontier-core).
 */
public final class FrontierPlugin extends JavaPlugin implements Listener {

    private FrontierConfig frontierConfig;
    private MessageService messageService;
    private SoftDepends softDepends;
    private StorageProvider storageProvider;
    private AccountDao accountDao;
    private ItemRegistry itemRegistry;
    private AccountService accountService;
    private EmbeddedJdaBot discordBot;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        Path dataDir = getDataFolder().toPath();
        EnvLoader envLoader = new EnvLoader(dataDir.resolve(".env"), getLogger());
        this.frontierConfig = FrontierConfig.load(getConfig(), envLoader);
        this.messageService = new MessageService(this);
        this.softDepends = new SoftDepends();

        try {
            this.storageProvider = StorageFactory.create(
                    frontierConfig.storageDialect(),
                    dataDir,
                    frontierConfig.databaseFile(),
                    frontierConfig.databasePoolSize(),
                    getLogger()
            );
            this.accountDao = new SqliteAccountDao(storageProvider);
            this.accountDao.initializeSchema();
        } catch (Exception ex) {
            getLogger().severe("Database initialization failed; disabling FrontierCore: " + ex.getMessage());
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        this.itemRegistry = new ItemRegistry(this);
        this.itemRegistry.loadFromResources(this);

        this.accountService = new AccountService(accountDao, storageProvider, frontierConfig, getLogger());

        this.discordBot = new EmbeddedJdaBot(frontierConfig, getLogger());
        this.discordBot.start();

        Bukkit.getPluginManager().registerEvents(this, this);

        FrontierDebugCommand debugCmd = new FrontierDebugCommand(this);
        PluginCommand cmd = getCommand("frontier");
        if (cmd != null) {
            cmd.setExecutor(debugCmd);
            cmd.setTabCompleter(debugCmd);
        }

        getLogger().info(String.format(
                "FrontierCore enabled | Center=(%.1f, %.1f) Radii=(%.0f/%.0f/%.0f) | Discord=%s | SoftDepends=[%s]",
                frontierConfig.centerX(),
                frontierConfig.centerZ(),
                frontierConfig.greenRadius(),
                frontierConfig.yellowRadius(),
                frontierConfig.redRadius(),
                discordBot.statusLabel(),
                softDepends.summary()
        ));
    }

    @Override
    public void onDisable() {
        if (storageProvider != null) {
            try {
                storageProvider.drainAsyncWrites();
                if (accountService != null) {
                    try {
                        accountService.flushAllSync();
                    } catch (RuntimeException ex) {
                        getLogger().log(Level.SEVERE, "Final account flush failed during shutdown", ex);
                    }
                }
            } finally {
                storageProvider.shutdown();
            }
        }
        if (discordBot != null) {
            discordBot.shutdown();
        }
        getLogger().info("FrontierCore disabled cleanly.");
    }

    @EventHandler
    public void onAsyncPlayerPreLogin(AsyncPlayerPreLoginEvent event) {
        try {
            accountService.preload(event.getUniqueId(), event.getName());
        } catch (RuntimeException ex) {
            getLogger().log(Level.SEVERE, "Failed to preload account for " + event.getUniqueId(), ex);
            event.disallow(
                    AsyncPlayerPreLoginEvent.Result.KICK_OTHER,
                    Component.text("Unable to load your account right now. Please try rejoining in a moment.", NamedTextColor.RED)
            );
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        String name = event.getPlayer().getName();
        if (!accountService.isCached(uuid)) {
            storageProvider.executeAsync(() -> accountService.preload(uuid, name));
        }
    }

    public FrontierConfig getFrontierConfig() {
        return frontierConfig;
    }

    public MessageService getMessageService() {
        return messageService;
    }

    public SoftDepends getSoftDepends() {
        return softDepends;
    }

    public StorageProvider getStorageProvider() {
        return storageProvider;
    }

    public ItemRegistry getItemRegistry() {
        return itemRegistry;
    }

    public AccountService getAccountService() {
        return accountService;
    }

    public EmbeddedJdaBot getDiscordBot() {
        return discordBot;
    }
}
