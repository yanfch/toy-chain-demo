package io.toychain.chain.snapshot;

import io.toychain.chain.BlockIndex;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/**
 * @author yanfucheng created on 2025-12-31
 */
public class InMemorySnapshotStore implements SnapshotStore {

    private final List<Snapshot> snapshots = new ArrayList<>();

    @Override
    public void save(Snapshot snapshot) {
        this.snapshots.add(snapshot);
    }

    @Override
    public Snapshot loadLatest() {
        if (snapshots.isEmpty()) {
            return null;
        }
        return snapshots.getLast();
    }

    /**
     * Return all stored snapshots in insertion order (oldest → newest).
     */
    @Override
    public List<Snapshot> loadAll() {
        return Collections.unmodifiableList(snapshots);
    }

    @Override
    public Snapshot findNearestAncestorSnapshot(BlockIndex newTip, Function<String, BlockIndex> indexResolver) {

        if (snapshots.isEmpty() || newTip == null) {
            return null;
        }

        Snapshot best = null;
        long bestHeight = -1;

        for (Snapshot snapshot : snapshots) {
            BlockIndex snapIdx = indexResolver.apply(snapshot.getBlockHash());
            if (snapIdx == null) {
                continue;
            }

            if (snapIdx.isAncestorOf(newTip)) {
                if (snapIdx.height() > bestHeight) {
                    best = snapshot;
                    bestHeight = snapIdx.height();
                }
            }
        }

        return best;
    }

    @Override
    public void deleteByBlockHash(String blockHash) {
        snapshots.removeIf(s -> s.getBlockHash().equals(blockHash));
    }
}
