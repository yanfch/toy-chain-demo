package io.toychain.chain.snapshot;

import io.toychain.chain.BlockIndex;

/**
 * @author yanfucheng created on 2026-01-08
 */
public interface SnapshotPolicy {

    /**
     * Decide whether a snapshot should be created
     * after this block becomes the new best tip.
     */
    boolean shouldSnapshot(BlockIndex newTip);
}
