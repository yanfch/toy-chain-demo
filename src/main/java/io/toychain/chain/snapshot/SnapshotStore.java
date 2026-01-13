package io.toychain.chain.snapshot;

import io.toychain.chain.BlockIndex;

import java.util.List;
import java.util.function.Function;

/**
 * @author yanfucheng created on 2025-12-31
 */
public interface SnapshotStore {

    void save(Snapshot snapshot);

    Snapshot loadLatest();

    List<Snapshot> loadAll();

    Snapshot findNearestAncestorSnapshot(
        BlockIndex newTip,
        Function<String, BlockIndex> indexResolver
    );

    void deleteByBlockHash(String blockHash);
}
