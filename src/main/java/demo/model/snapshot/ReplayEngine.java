package demo.model.snapshot;

import demo.Blockchain;
import demo.model.BlockIndex;

import java.util.ArrayList;
import java.util.List;

/**
 * MVP9: restore state from snapshot, then replay (redo) blocks to best tip.
 *
 * @author yanfucheng created on 2025-12-31
 */
public class ReplayEngine {

    public void replayFrom(Blockchain chain, Snapshot snapshot) {
        // 1) restore state from snapshot (absolute state)
        chain.restoreState(snapshot.toState());

        // 2) locate snapshot position in the chain index
        BlockIndex cursor = chain.getIndexByHash(snapshot.getBlockHash());
        if (cursor == null) {
            throw new IllegalStateException("snapshot block not found in chain: " + snapshot.getBlockHash());
        }
        // 3) walk backward from best tip to cursor, collecting blocks to replay
        BlockIndex tip = chain.getBestTipIndex();

        List<BlockIndex> toReplayBackward = new ArrayList<>();
        BlockIndex p = tip;

        // move up until we reach the same height as cursor
        while (p != null && p.height() > cursor.height()) {
            toReplayBackward.add(p);
            p = p.parent();
        }

        // 4) cursor must be ancestor of tip (same height must match hash)
        if (p == null || !p.hash().equals(cursor.hash())) {
            throw new IllegalStateException("snapshot is not ancestor of best tip");
        }

        // 5) replay in forward order (from cursor+1 up to tip)
        for (int i = toReplayBackward.size() - 1; i >= 0; i--) {
            chain.redoBlock(toReplayBackward.get(i));
        }
    }

}
