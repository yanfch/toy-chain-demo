package io.toychain.chain.snapshot;

import io.toychain.chain.BlockIndex;
import io.toychain.chain.State;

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
