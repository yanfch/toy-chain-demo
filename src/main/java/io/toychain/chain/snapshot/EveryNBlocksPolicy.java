package io.toychain.chain.snapshot;

import io.toychain.chain.BlockIndex;

/**
 * @author yanfucheng created on 2026-01-08
 */
public class EveryNBlocksPolicy implements SnapshotPolicy {

    private final int interval;

    public EveryNBlocksPolicy(int interval) {
        if (interval <= 0) {
            throw new IllegalArgumentException("interval must be > 0");
        }
        this.interval = interval;
    }

    @Override
    public boolean shouldSnapshot(BlockIndex newTip) {
        return newTip.height() % interval == 0;
    }
}
