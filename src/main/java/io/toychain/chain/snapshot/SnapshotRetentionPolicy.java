package io.toychain.chain.snapshot;

/**
 * @author yanfucheng created on 2026-01-08
 */
public interface SnapshotRetentionPolicy {

    /**
     * Called after a snapshot is added.
     * Allows eviction / cleanup.
     */
    void onSnapshotAdded(SnapshotStore snapshotStore);
}
