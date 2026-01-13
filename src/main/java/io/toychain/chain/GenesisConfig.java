package io.toychain.chain;

import java.util.List;

/**
 * @author yanfucheng created on 2026-01-05
 */
public record GenesisConfig(
    long timestamp,
    long work,
    Merkle.Hash32 txRoot,
    String parentHash
) {
    public static GenesisConfig DEFAULT() {
        return new GenesisConfig(
            System.currentTimeMillis(),         // deterministic timestamp
            1L,                                 // initial work
            Merkle.merkleRoot(List.of()),       // empty tx root
            "0".repeat(64)                // no parent
        );
    }
}
