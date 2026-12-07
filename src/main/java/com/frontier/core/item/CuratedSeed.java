package com.frontier.core.item;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.Reader;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/** Server independent parser and content-budget validator for curated-seed.json. */
public final class CuratedSeed {

    private final JsonObject root;

    private CuratedSeed(JsonObject root) {
        this.root = root;
    }

    public static CuratedSeed parse(Reader reader) {
        JsonElement element = JsonParser.parseReader(reader);
        if (!element.isJsonObject()) {
            throw new IllegalArgumentException("Curated seed root must be a JSON object");
        }
        CuratedSeed seed = new CuratedSeed(element.getAsJsonObject());
        seed.validate();
        return seed;
    }

    public JsonArray culinaryBuffs() {
        return root.getAsJsonArray("culinary_buffs");
    }

    public JsonArray gemRelics() {
        return root.getAsJsonArray("gem_relics");
    }

    public JsonArray extractionItems() {
        return root.getAsJsonArray("extraction_items");
    }

    public JsonArray contractsAndBounties() {
        return root.getAsJsonArray("contracts_and_bounties");
    }

    public Optional<JsonObject> findItem(String id) {
        if (id == null) return Optional.empty();
        for (JsonArray entries : new JsonArray[]{culinaryBuffs(), gemRelics(), extractionItems()}) {
            for (JsonElement entry : entries) {
                JsonObject item = entry.getAsJsonObject();
                if (id.equals(item.get("id").getAsString())) return Optional.of(item);
            }
        }
        return Optional.empty();
    }

    public Optional<JsonObject> findContract(String id) {
        if (id == null) return Optional.empty();
        for (JsonElement entry : contractsAndBounties()) {
            JsonObject contract = entry.getAsJsonObject();
            if (id.equals(contract.get("id").getAsString())) return Optional.of(contract);
        }
        return Optional.empty();
    }

    private void validate() {
        JsonArray culinary = requireArray("culinary_buffs");
        JsonArray gems = requireArray("gem_relics");
        requireArray("extraction_items");
        JsonArray contracts = requireArray("contracts_and_bounties");
        if (culinary.size() > 15) throw new IllegalArgumentException("At most 15 culinary buffs are allowed");
        if (gems.size() != 8) throw new IllegalArgumentException("Exactly 8 gem relics are required");
        if (contracts.size() < 25 || contracts.size() > 30) {
            throw new IllegalArgumentException("Contract count must be between 25 and 30");
        }

        Set<String> ids = new HashSet<>();
        for (String category : new String[]{"culinary_buffs", "gem_relics", "extraction_items"}) {
            for (JsonElement entry : root.getAsJsonArray(category)) {
                JsonObject item = entry.getAsJsonObject();
                requireUniqueId(ids, item);
                if (!item.has("weight") || item.get("weight").getAsDouble() < 0) {
                    throw new IllegalArgumentException("Item weight must be non-negative");
                }
            }
        }
        for (JsonElement entry : contracts) requireUniqueId(ids, entry.getAsJsonObject());
    }

    private JsonArray requireArray(String key) {
        if (!root.has(key) || !root.get(key).isJsonArray()) {
            throw new IllegalArgumentException("Missing curated seed array: " + key);
        }
        return root.getAsJsonArray(key);
    }

    private static void requireUniqueId(Set<String> ids, JsonObject entry) {
        if (!entry.has("id") || !ids.add(entry.get("id").getAsString())) {
            throw new IllegalArgumentException("Missing or duplicate curated id");
        }
    }
}
