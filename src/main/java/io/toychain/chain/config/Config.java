package io.toychain.chain.config;

import io.toychain.chain.GenesisConfig;
import io.toychain.chain.snapshot.SnapshotPolicy;
import io.toychain.chain.snapshot.SnapshotRetentionPolicy;

/**
 * @author yanfucheng created on 2026-01-08
 */
public record Config(
    int difficulty,
    long expectedBlockTimeMillis,
    int retargetInterval,
    GenesisConfig genesisConfig,
    SnapshotPolicy snapshotPolicy,
    SnapshotRetentionPolicy snapshotRetentionPolicy
) {
    public Config(int difficulty,
                  long expectedBlockTimeMillis,
                  int retargetInterval,
                  GenesisConfig genesisConfig,
                  SnapshotPolicy snapshotPolicy,
                  SnapshotRetentionPolicy snapshotRetentionPolicy) {
        this.difficulty = Math.max(0, difficulty);
        this.expectedBlockTimeMillis = expectedBlockTimeMillis;
        this.retargetInterval = retargetInterval;
        this.genesisConfig = genesisConfig;
        this.snapshotPolicy = (snapshotPolicy != null) ? snapshotPolicy : (tip -> false);
        this.snapshotRetentionPolicy = (snapshotRetentionPolicy != null) ? snapshotRetentionPolicy : (store -> {});
    }

    public static Config ofDifficulty(int difficulty) {
        return new Config(difficulty, 0L, 0, GenesisConfig.DEFAULT(), null, null);
    }

    public static Config ofRetarget(int difficulty, long expectedBlockTimeMillis, int retargetInterval) {
        return new Config(difficulty, expectedBlockTimeMillis, retargetInterval, GenesisConfig.DEFAULT(), null, null);
    }
}
