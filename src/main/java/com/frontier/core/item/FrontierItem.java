package com.frontier.core.item;

import org.bukkit.Material;

import java.util.Map;

/**
 * Immutable item definition loaded into RAM from curated-seed.json.
 * Runtime ItemStacks store only frontier:item_id + frontier:tier in PDC (Faceland Pattern).
 */
public record FrontierItem(
        String id,
        ItemCategory category,
        String displayName,
        String sourceMod,
        Material baseMaterial,
        int customModelData,
        byte tier,
        double weight,
        String lore,
        String textureKey,
        String buffEffect,
        int buffDurationSec,
        int buffAmplifier,
        long orderBaseXu,
        String gemEffectType,
        Map<String, Double> gemParams
) {
    public enum ItemCategory {
        CULINARY,
        GEM_RELIC,
        EXTRACTION
    }
}
