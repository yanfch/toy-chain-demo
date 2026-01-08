package demo;

import demo.model.Block;
import demo.model.BlockIndex;
import demo.model.GenesisConfig;
import demo.model.State;
import demo.model.blockstore.InMemoryBlockStore;
import demo.model.config.Config;
import demo.model.snapshot.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * @author yanfucheng created on 2026-01-08
 */
public class BlockchainMvp13SnapshotPolicyTest {

    @Test
    void snapshot_should_be_created_every_n_blocks() {
        SnapshotPolicy policy = new EveryNBlocksPolicy(2);

        // mock BlockIndex
        BlockIndex h1 = atHeight(1);
        BlockIndex h2 = atHeight(2);
        BlockIndex h3 = atHeight(3);
        BlockIndex h4 = atHeight(4);

        assertFalse(policy.shouldSnapshot(h1));
        assertTrue(policy.shouldSnapshot(h2));
        assertFalse(policy.shouldSnapshot(h3));
        assertTrue(policy.shouldSnapshot(h4));
    }

    @Test
    void retention_policy_should_evict_old_snapshots() {
        SnapshotStore store = new InMemorySnapshotStore();
        SnapshotRetentionPolicy retention = new MaxCountRetentionPolicy(2);

        store.save(mkSnapshot(1));
        retention.onSnapshotAdded(store);

        store.save(mkSnapshot(2));
        retention.onSnapshotAdded(store);

        store.save(mkSnapshot(3));
        retention.onSnapshotAdded(store);

        List<Snapshot> snapshots = store.loadAll();

        assertEquals(2, snapshots.size());
        assertTrue(containsBlockHash(snapshots, "snap-2"));
        assertTrue(containsBlockHash(snapshots, "snap-3"));
        assertFalse(containsBlockHash(snapshots, "snap-1"));
    }

    @Test
    void snapshot_should_be_created_automatically_on_canonical_chain() {
        SnapshotPolicy policy = new EveryNBlocksPolicy(2);
        SnapshotRetentionPolicy retention = new MaxCountRetentionPolicy(10);

        SnapshotStore snapshotStore = new InMemorySnapshotStore();

        Blockchain chain = new Blockchain(
            new InMemoryBlockStore(),
            snapshotStore,
            new Config(
                0,
                0L,
                0,
                GenesisConfig.DEFAULT(),
                policy,
                retention
            )
        );

        // height 1
        chain.mineOnTip();
        assertEquals(0, snapshotStore.loadAll().size());

        // height 2 -> snapshot
        chain.mineOnTip();
        assertEquals(1, snapshotStore.loadAll().size());
        assertEquals(2, snapshotStore.loadAll().getFirst().getHeight());

        // height 3
        chain.mineOnTip();
        assertEquals(1, snapshotStore.loadAll().size());

        // height 4 -> snapshot
        chain.mineOnTip();
        List<Snapshot> snapshots = snapshotStore.loadAll();

        assertEquals(2, snapshots.size());

        List<Long> heights = snapshots.stream()
            .map(Snapshot::getHeight)
            .toList();
        assertTrue(heights.contains(2L));
        assertTrue(heights.contains(4L));
    }

    @Test
    void snapshot_should_not_be_created_on_non_canonical_fork() {
        SnapshotPolicy policy = new EveryNBlocksPolicy(1); // snapshot every block
        SnapshotRetentionPolicy retention = new MaxCountRetentionPolicy(10);

        SnapshotStore snapshotStore = new InMemorySnapshotStore();

        Blockchain chain = new Blockchain(
            new InMemoryBlockStore(),
            snapshotStore,
            new Config(
                0,
                0L,
                0,
                GenesisConfig.DEFAULT(),
                policy,
                retention
            )
        );

        // main chain: height 1
        Block a1 = chain.mineOnTip();
        assertEquals(1, snapshotStore.loadAll().size());

        // fork from genesis (non-canonical)
        chain.mineOn(chain.genesis().getHash());
        // fork block should NOT trigger snapshot because it is not bestTip
        assertEquals(1, snapshotStore.loadAll().size());

        // extend main chain to height 2
        chain.mineOn(a1.getHash());
        assertEquals(2, snapshotStore.loadAll().size());

        // ensure snapshots correspond only to canonical chain heights
        List<Long> heights = snapshotStore.loadAll().stream()
            .map(Snapshot::getHeight)
            .toList();

        assertTrue(heights.contains(1L));
        assertTrue(heights.contains(2L));
    }


    private BlockIndex atHeight(int height) {
        return new BlockIndex("h" + height, null, height, 0, null);
    }

    private Snapshot mkSnapshot(long height) {
        String hash = "snap-" + height;
        State state = new State();
        return new Snapshot(hash, height, state.getBalance(), state.getNonce());
    }

    private boolean containsBlockHash(List<Snapshot> snapshots, String blockHash) {
        return snapshots.stream().anyMatch(snapshot -> snapshot.getBlockHash().equals(blockHash));
    }
}
