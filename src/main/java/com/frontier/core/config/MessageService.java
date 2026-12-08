package com.frontier.core.config;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Adventure MiniMessage i18n service backed by bundled {@code messages_vi.yml}
 * and user-editable overrides in the plugin data folder.
 */
public final class MessageService {

    public static final String FILE_NAME = "messages_vi.yml";

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    private final Path overrideFile;
    private final Supplier<InputStream> defaultStreamSupplier;
    private final Logger logger;
    private volatile Map<String, String> messages = Map.of();

    public MessageService(JavaPlugin plugin) {
        this(
                Objects.requireNonNull(plugin, "plugin must not be null").getDataFolder().toPath(),
                () -> plugin.getResource(FILE_NAME),
                plugin.getLogger()
        );
    }

    public MessageService(Path dataFolder, Supplier<InputStream> defaultStreamSupplier, Logger logger) {
        Objects.requireNonNull(dataFolder, "dataFolder must not be null");
        this.overrideFile = dataFolder.resolve(FILE_NAME);
        this.defaultStreamSupplier = Objects.requireNonNull(defaultStreamSupplier, "defaultStreamSupplier must not be null");
        this.logger = Objects.requireNonNull(logger, "logger must not be null");
        reload();
    }

    public void reload() {
        ensureOverrideFileExists();

        Map<String, String> merged = new LinkedHashMap<>();
        try (InputStream bundled = defaultStreamSupplier.get()) {
            if (bundled != null) {
                YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                        new InputStreamReader(bundled, StandardCharsets.UTF_8));
                flatten("", defaults, merged);
            } else {
                logger.warning("Bundled " + FILE_NAME + " resource not found.");
            }
        } catch (IOException ex) {
            logger.warning("Failed to read bundled " + FILE_NAME + ": " + ex.getMessage());
        }

        if (Files.isRegularFile(overrideFile)) {
            try (InputStreamReader reader = new InputStreamReader(
                    Files.newInputStream(overrideFile), StandardCharsets.UTF_8)) {
                YamlConfiguration overrides = YamlConfiguration.loadConfiguration(reader);
                flatten("", overrides, merged);
            } catch (IOException ex) {
                logger.warning("Failed to read override " + overrideFile + ": " + ex.getMessage());
            }
        }

        this.messages = Collections.unmodifiableMap(merged);
    }

    public Component render(String key) {
        return render(key, Map.of());
    }

    public Component render(String key, Map<String, String> placeholders) {
        if (key == null || key.isBlank()) {
            logger.warning("Requested blank message key.");
            return Component.text("[missing:]", NamedTextColor.RED);
        }
        String template = messages.get(key);
        if (template == null) {
            logger.warning("Missing message key: " + key);
            return Component.text("[missing:" + key + "]", NamedTextColor.RED);
        }
        if (placeholders == null || placeholders.isEmpty()) {
            return MINI_MESSAGE.deserialize(template);
        }
        TagResolver.Builder resolver = TagResolver.builder();
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            if (entry.getKey() != null && !entry.getKey().isBlank()) {
                String value = entry.getValue() == null ? "" : entry.getValue();
                resolver.resolver(Placeholder.unparsed(entry.getKey(), value));
            }
        }
        return MINI_MESSAGE.deserialize(template, resolver.build());
    }

    public String raw(String key) {
        if (key == null || key.isBlank()) {
            logger.warning("Requested blank raw message key.");
            return "[missing:]";
        }
        String value = messages.get(key);
        if (value == null) {
            logger.warning("Missing message key: " + key);
            return "[missing:" + key + "]";
        }
        return value;
    }

    public int keyCount() {
        return messages.size();
    }

    public Set<String> keys() {
        return messages.keySet();
    }

    private void ensureOverrideFileExists() {
        if (Files.exists(overrideFile)) {
            return;
        }
        try {
            Path parent = overrideFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (InputStream bundled = defaultStreamSupplier.get()) {
                if (bundled != null) {
                    Files.copy(bundled, overrideFile);
                }
            }
        } catch (IOException ex) {
            logger.warning("Could not copy default " + FILE_NAME + " to " + overrideFile + ": " + ex.getMessage());
        }
    }

    private static void flatten(String prefix, ConfigurationSection section, Map<String, String> out) {
        for (String key : section.getKeys(false)) {
            String fullKey = prefix.isEmpty() ? key : prefix + "." + key;
            Object value = section.get(key);
            if (value instanceof ConfigurationSection child) {
                flatten(fullKey, child, out);
            } else if (value != null) {
                out.put(fullKey, String.valueOf(value));
            }
        }
    }
}
