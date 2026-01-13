package io.toychain.chain.snapshot;

import io.toychain.chain.Blockchain;
import io.toychain.chain.BlockIndex;

import java.util.ArrayList;
import java.util.List;

/**
 * MVP9: restore state from snapshot, then replay (redo) blocks to best tip.
 *
 * @author yanfucheng created on 2025-12-31
 */
public class ReplayEngine {

    public void replayFrom(Blockchain chain, SnapshotStore store) {
        Snapshot snapshot = selectSnapshot(chain, store);

        if (snapshot == null) {
            throw new IllegalStateException("no usable snapshot found");
            // 或：fallback 到 genesis replay（后续再做）
        }

        replayFrom(chain, snapshot);
    }

    public void replayFrom(Blockchain chain, Snapshot snapshot) {
        // 1) restore state from snapshot (absolute state)
        chain.restoreState(snapshot.toState());

        // 2) locate snapshot position in the chain index
        BlockIndex cursor = chain.getIndexByHash(snapshot.getBlockHash());
        if (cursor == null) {
            throw new IllegalStateException("snapshot block not found in chain: " + snapshot.getBlockHash());
        }
        // 3) validate snapshot position and compute replay distance
        BlockIndex tip = chain.getBestTipIndex();

        if (!cursor.isAncestorOf(tip)) {
            throw new IllegalStateException("snapshot is not ancestor of best tip");
        }

        // replayCount blocks strictly after snapshot up to best tip
        int replayCount = cursor.distanceTo(tip);

        // 4) collect blocks to replay (from tip backward)
        List<BlockIndex> toReplayBackward = new ArrayList<>(replayCount);
        BlockIndex p = tip;

        for (int i = 0; i < replayCount; i++) {
            toReplayBackward.add(p);
            p = p.parent();
        }

        // 5) replay in forward order (from cursor+1 up to tip)
        for (int i = toReplayBackward.size() - 1; i >= 0; i--) {
            chain.redoBlock(toReplayBackward.get(i));
        }
    }

    private Snapshot selectSnapshot(Blockchain chain, SnapshotStore store) {
        List<Snapshot> snapshots = store.loadAll();

        // from the newest to oldest
        for (int i = snapshots.size() - 1; i >= 0; i--) {
            Snapshot s = snapshots.get(i);

            BlockIndex snapshotIndex = chain.getIndexByHash(s.getBlockHash());
            BlockIndex bestTip = chain.getBestTipIndex();

            if (snapshotIndex != null && snapshotIndex.isAncestorOf(bestTip)) {
                return s;
            }
        }
        return null;
    }

}
