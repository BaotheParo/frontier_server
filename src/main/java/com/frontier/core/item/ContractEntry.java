package com.frontier.core.item;

/**
 * Curated contract/bounty template loaded from curated-seed.json.
 */
public record ContractEntry(
        String id,
        String title,
        String category,
        String source,
        String targetType,
        String target,
        int amountMin,
        int amountMax,
        long xuPerUnit,
        long gloryReward
) {
}
