package demo.model.snapshot;

import demo.model.BlockIndex;
import demo.model.State;

import java.util.HashMap;
import java.util.Objects;

/**
 * @author yanfucheng created on 2025-12-31
 */
public class StateSnapshotter {

    public Snapshot take(BlockIndex blockIndex, State state) {
        Objects.requireNonNull(blockIndex, "blockIndex");
        Objects.requireNonNull(state, "state");

        return new Snapshot(
            blockIndex.hash(),
            blockIndex.height(),
            new HashMap<>(state.getBalance()),
            new HashMap<>(state.getNonce())
        );
    }

}
