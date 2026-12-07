package com.frontier.core.item;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * In-memory registry of all curated Frontier items and contracts.
 * Enforces Faceland Pattern: ItemStack PDC stores ONLY frontier:item_id (String) + frontier:tier (Byte).
 */
public final class ItemRegistry {

    private final NamespacedKey itemIdKey;
    private final NamespacedKey tierKey;
    private final Map<String, FrontierItem> items = new ConcurrentHashMap<>();
    private final List<ContractEntry> contracts = new ArrayList<>();
    private final Logger logger;

    public ItemRegistry(Plugin plugin) {
        this.itemIdKey = new NamespacedKey(plugin, "item_id");
        this.tierKey = new NamespacedKey(plugin, "tier");
        this.logger = plugin.getLogger();
    }

    public void loadFromResources(Plugin plugin) {
        items.clear();
        contracts.clear();

        try (InputStream stream = plugin.getResource("data/curated-seed.json")) {
            if (stream == null) {
                throw new IllegalStateException("Missing resource data/curated-seed.json inside plugin jar");
            }
            CuratedSeed seed = CuratedSeed.parse(new InputStreamReader(stream, StandardCharsets.UTF_8));

            loadCulinary(seed.culinaryBuffs());
            loadGems(seed.gemRelics());
            loadExtraction(seed.extractionItems());
            loadContracts(seed.contractsAndBounties());

            logger.info(String.format(
                    "ItemRegistry loaded %d items (%d culinary, %d gems, %d extraction) and %d contracts.",
                    items.size(),
                    countCategory(FrontierItem.ItemCategory.CULINARY),
                    countCategory(FrontierItem.ItemCategory.GEM_RELIC),
                    countCategory(FrontierItem.ItemCategory.EXTRACTION),
                    contracts.size()
            ));
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to load curated-seed.json", ex);
        }
    }

    private void loadCulinary(JsonArray arr) {
        if (arr == null) return;
        for (JsonElement el : arr) {
            JsonObject o = el.getAsJsonObject();
            String id = o.get("id").getAsString();
            Material mat = parseMaterial(o.get("base_material").getAsString(), Material.COOKED_BEEF);
            FrontierItem item = new FrontierItem(
                    id,
                    FrontierItem.ItemCategory.CULINARY,
                    o.get("display_name").getAsString(),
                    o.get("source_mod").getAsString(),
                    mat,
                    o.get("custom_model_data").getAsInt(),
                    o.get("tier").getAsByte(),
                    o.get("weight").getAsDouble(),
                    o.get("lore").getAsString(),
                    o.get("texture_key").getAsString(),
                    o.get("buff_effect").getAsString(),
                    o.get("buff_duration_sec").getAsInt(),
                    o.get("buff_amplifier").getAsInt(),
                    o.get("order_base_xu").getAsLong(),
                    "",
                    Map.of()
            );
            items.put(id, item);
        }
    }

    private void loadGems(JsonArray arr) {
        if (arr == null) return;
        for (JsonElement el : arr) {
            JsonObject o = el.getAsJsonObject();
            String id = o.get("id").getAsString();
            Material mat = parseMaterial(o.get("base_material").getAsString(), Material.EMERALD);
            Map<String, Double> params = new LinkedHashMap<>();
            if (o.has("params") && o.get("params").isJsonObject()) {
                for (Map.Entry<String, JsonElement> entry : o.getAsJsonObject("params").entrySet()) {
                    if (entry.getValue().isJsonPrimitive() && entry.getValue().getAsJsonPrimitive().isNumber()) {
                        params.put(entry.getKey(), entry.getValue().getAsDouble());
                    }
                }
            }
            String effectType = o.get("effect_type").getAsString();
            FrontierItem item = new FrontierItem(
                    id,
                    FrontierItem.ItemCategory.GEM_RELIC,
                    o.get("display_name").getAsString(),
                    o.get("source_mod").getAsString(),
                    mat,
                    o.get("custom_model_data").getAsInt(),
                    o.get("tier").getAsByte(),
                    o.get("weight").getAsDouble(),
                    "Ngọc chiến thuật (" + effectType + ") — Giám định & gắn trang bị.",
                    o.get("texture_key").getAsString(),
                    "",
                    0,
                    0,
                    0L,
                    effectType,
                    Collections.unmodifiableMap(params)
            );
            items.put(id, item);
        }
    }

    private void loadExtraction(JsonArray arr) {
        if (arr == null) return;
        for (JsonElement el : arr) {
            JsonObject o = el.getAsJsonObject();
            String id = o.get("id").getAsString();
            Material mat = parseMaterial(o.get("base_material").getAsString(), Material.PAPER);
            FrontierItem item = new FrontierItem(
                    id,
                    FrontierItem.ItemCategory.EXTRACTION,
                    o.get("display_name").getAsString(),
                    o.get("source_mod").getAsString(),
                    mat,
                    o.get("custom_model_data").getAsInt(),
                    o.get("tier").getAsByte(),
                    o.get("weight").getAsDouble(),
                    o.get("lore").getAsString(),
                    o.get("texture_key").getAsString(),
                    "",
                    0,
                    0,
                    0L,
                    "",
                    Map.of()
            );
            items.put(id, item);
        }
    }

    private void loadContracts(JsonArray arr) {
        if (arr == null) return;
        for (JsonElement el : arr) {
            JsonObject o = el.getAsJsonObject();
            contracts.add(new ContractEntry(
                    o.get("id").getAsString(),
                    o.get("title").getAsString(),
                    o.get("category").getAsString(),
                    o.get("source").getAsString(),
                    o.get("target_type").getAsString(),
                    o.get("target").getAsString(),
                    o.get("amount_min").getAsInt(),
                    o.get("amount_max").getAsInt(),
                    o.get("xu_per_unit").getAsLong(),
                    o.get("glory_reward").getAsLong()
            ));
        }
    }

    private Material parseMaterial(String name, Material fallback) {
        Material mat = Material.matchMaterial(name);
        if (mat == null) {
            logger.warning("Unknown base_material '" + name + "', falling back to " + fallback.name());
            return fallback;
        }
        return mat;
    }

    private long countCategory(FrontierItem.ItemCategory category) {
        return items.values().stream().filter(i -> i.category() == category).count();
    }

    public Optional<FrontierItem> getById(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(items.get(id));
    }

    public Collection<FrontierItem> getAllItems() {
        return Collections.unmodifiableCollection(items.values());
    }

    public List<ContractEntry> getContracts() {
        return Collections.unmodifiableList(contracts);
    }

    /**
     * Create a Paper ItemStack storing ONLY frontier:item_id + frontier:tier in PDC.
     */
    public Optional<ItemStack> createItemStack(String id, int amount, Byte tierOverride) {
        FrontierItem def = items.get(id);
        if (def == null) {
            return Optional.empty();
        }
        byte effectiveTier = tierOverride != null ? tierOverride : def.tier();
        ItemStack stack = new ItemStack(def.baseMaterial(), Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            NamedTextColor tierColor = switch (effectiveTier) {
                case 4 -> NamedTextColor.LIGHT_PURPLE;
                case 3 -> NamedTextColor.GOLD;
                case 2 -> NamedTextColor.AQUA;
                default -> NamedTextColor.WHITE;
            };
            meta.displayName(Component.text(def.displayName(), tierColor).decoration(TextDecoration.ITALIC, false));
            List<Component> loreLines = new ArrayList<>();
            loreLines.add(Component.text(def.lore(), NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
            if (def.weight() > 0.0) {
                loreLines.add(Component.text("Trọng lượng: " + def.weight() + " | Bậc " + effectiveTier, NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false));
            }
            meta.lore(loreLines);
            meta.setCustomModelData(def.customModelData());

            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(itemIdKey, PersistentDataType.STRING, def.id());
            pdc.set(tierKey, PersistentDataType.BYTE, effectiveTier);
            stack.setItemMeta(meta);
        }
        return Optional.of(stack);
    }

    public Optional<String> readItemId(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) {
            return Optional.empty();
        }
        PersistentDataContainer pdc = stack.getItemMeta().getPersistentDataContainer();
        return Optional.ofNullable(pdc.get(itemIdKey, PersistentDataType.STRING));
    }

    public Optional<FrontierItem> resolveItem(ItemStack stack) {
        return readItemId(stack).flatMap(this::getById);
    }

    public byte readTier(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return 0;
        }
        Byte val = stack.getItemMeta().getPersistentDataContainer().get(tierKey, PersistentDataType.BYTE);
        return val == null ? 0 : val;
    }

    public boolean isRelic(ItemStack stack) {
        return readItemId(stack).map(id -> id.startsWith("relic_")).orElse(false);
    }

    public double getWeight(ItemStack stack) {
        return resolveItem(stack).map(item -> item.weight() * stack.getAmount()).orElse(0.0);
    }
}
