package io.toychain.chain.snapshot;

import java.util.List;

/**
 * @author yanfucheng created on 2026-01-08
 */
public class MaxCountRetentionPolicy implements SnapshotRetentionPolicy {

    private final int maxSnapshots;

    public MaxCountRetentionPolicy(int maxSnapshots) {
        if (maxSnapshots <= 0) {
            throw new IllegalArgumentException("maxSnapshots must be > 0");
        }
        this.maxSnapshots = maxSnapshots;
    }

    @Override
    public void onSnapshotAdded(SnapshotStore snapshotStore) {
        List<Snapshot> all = snapshotStore.loadAll();

        if (all.size() <= maxSnapshots) {
            return;
        }

        int toRemove = all.size() - maxSnapshots;

        for (int i = 0; i < toRemove; i++) {
            snapshotStore.deleteByBlockHash(all.get(i).getBlockHash());
        }
    }
}
