package demo;

import demo.model.Block;
import demo.model.GenesisConfig;
import demo.model.State;
import demo.model.blockstore.BlockStore;
import demo.model.blockstore.InMemoryBlockStore;
import demo.model.snapshot.InMemorySnapshotStore;
import demo.model.snapshot.Snapshot;
import demo.model.snapshot.SnapshotStore;
import demo.model.snapshot.StateSnapshotter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author yanfucheng created on 2026-01-06
 */
public class BlockchainMvp12SnapshotUndoOptimizeTest {

    @Test
    void reorg_should_restore_from_nearest_snapshot() {
        // --- setup ---
        BlockStore blockStore = new InMemoryBlockStore();
        SnapshotStore snapshotStore = new InMemorySnapshotStore();
        Blockchain chain = new Blockchain(blockStore, snapshotStore, 0, 0L, 0, GenesisConfig.DEFAULT());

        // faucet initial balance
        TestKeys.TestAccount alice = TestKeys.alice();
        TestKeys.TestAccount bob = TestKeys.bob();
        chain.faucet(alice.address(), 100);

        // A1
        chain.mineOnTip();

        // A2 (snapshot here)
        chain.mineOnTip();
        StateSnapshotter snapshotter = new StateSnapshotter();
        Snapshot snapshotA2 = snapshotter.take(
            chain.getBestTipIndex(),
            chain.getState()
        );
        snapshotStore.save(snapshotA2);

        // A3
        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 10, 1));
        chain.mineOnTip();

        // A4 (fork point)
        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 5, 2));
        chain.mineOnTip();
        String forkPoint = chain.getBestTipHash();

        // A5 (old best tip)
        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 1, 3));
        chain.mineOnTip();
        String oldTip = chain.getBestTipHash();

        // --- fork branch ---
        // B5 (from A4)
        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 20, 4));
        Block b5 = chain.mineOn(forkPoint, 5L); // higher work

        // B6
        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 3, 5));
        Block b6 = chain.mineOn(b5.getHash(), 5L);

        // --- assertions ---
        assertEquals(
            b6.getHash(),
            chain.getBestTipHash(),
            "new heavier fork should become best tip"
        );

        // state correctness check
        State state = chain.getState();

        long expectedAlice =
            100  // faucet
                -10  // A3
                -5   // A4
                -20  // B5
                -3;  // B6

        assertEquals(
            expectedAlice,
            state.balanceOf(alice.address()),
            "state should be restored from snapshot and replayed correctly"
        );

        // sanity: snapshot must be ancestor of best tip
        assertTrue(
            chain.getIndexByHash(snapshotA2.getBlockHash())
                .isAncestorOf(chain.getBestTipIndex()),
            "snapshot must be ancestor of new best tip"
        );
    }

    @Test
    void reorg_without_snapshot_should_fallback_to_undo_and_redo() {
        BlockStore blockStore = new InMemoryBlockStore();
        SnapshotStore snapshotStore = new InMemorySnapshotStore();
        Blockchain chain = new Blockchain(blockStore, snapshotStore, 0, 0L, 0, GenesisConfig.DEFAULT());

        TestKeys.TestAccount alice = TestKeys.alice();
        TestKeys.TestAccount bob = TestKeys.bob();
        chain.faucet(alice.address(), 100);

        // A1, A2
        chain.mineOnTip();
        chain.mineOnTip();

        // A3
        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 10, 1));
        chain.mineOnTip();

        // A4 (fork point)
        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 5, 2));
        chain.mineOnTip();
        String forkPoint = chain.getBestTipHash();

        // A5 (old tip)
        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 1, 3));
        chain.mineOnTip();

        // fork branch
        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 20, 4));
        Block b5 = chain.mineOn(forkPoint, 5L);

        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 3, 5));
        Block b6 = chain.mineOn(b5.getHash(), 5L);

        // new tip must win
        assertEquals(b6.getHash(), chain.getBestTipHash());

        // fallback undo/redo still produces correct state
        long expected =
            100
                -10
                -5
                -20
                -3;

        assertEquals(expected, chain.getState().balanceOf(alice.address()));
    }

    @Test
    void snapshot_after_fork_should_not_be_used_for_reorg() {
        BlockStore blockStore = new InMemoryBlockStore();
        SnapshotStore snapshotStore = new InMemorySnapshotStore();
        Blockchain chain = new Blockchain(blockStore, snapshotStore, 0, 0L, 0, GenesisConfig.DEFAULT());

        TestKeys.TestAccount alice = TestKeys.alice();
        TestKeys.TestAccount bob = TestKeys.bob();
        chain.faucet(alice.address(), 100);

        // A1
        chain.mineOnTip();

        // A2
        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 10, 1));
        chain.mineOnTip();

        // A3 (fork point)
        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 5, 2));
        chain.mineOnTip();
        String forkPoint = chain.getBestTipHash();

        // ❌ snapshot taken AFTER fork point
        StateSnapshotter snapshotter = new StateSnapshotter();
        Snapshot lateSnapshot = snapshotter.take(
            chain.getBestTipIndex(),
            chain.getState()
        );
        snapshotStore.save(lateSnapshot);

        // A4 (old tip)
        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 1, 3));
        chain.mineOnTip();

        // fork branch
        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 20, 4));
        Block b4 = chain.mineOn(forkPoint, 5L);

        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 3, 5));
        Block b5 = chain.mineOn(b4.getHash(), 5L);

        assertEquals(b5.getHash(), chain.getBestTipHash());

        // snapshot should NOT be used; fallback undo/redo result
        long expected =
            100
                -10
                -5
                -20
                -3;

        assertEquals(expected, chain.getState().balanceOf(alice.address()));
    }

    @Test
    void reorg_should_choose_nearest_ancestor_snapshot() {
        BlockStore blockStore = new InMemoryBlockStore();
        SnapshotStore snapshotStore = new InMemorySnapshotStore();
        Blockchain chain = new Blockchain(blockStore, snapshotStore, 0, 0L, 0, GenesisConfig.DEFAULT());

        TestKeys.TestAccount alice = TestKeys.alice();
        TestKeys.TestAccount bob = TestKeys.bob();
        chain.faucet(alice.address(), 100);

        StateSnapshotter snapshotter = new StateSnapshotter();

        // A1
        chain.mineOnTip();

        // A2 (snapshot #1)
        chain.mineOnTip();
        Snapshot snapA2 = snapshotter.take(
            chain.getBestTipIndex(),
            chain.getState()
        );
        snapshotStore.save(snapA2);

        // A3
        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 10, 1));
        chain.mineOnTip();

        // A4 (snapshot #2, nearer)
        Snapshot snapA4 = snapshotter.take(
            chain.getBestTipIndex(),
            chain.getState()
        );
        snapshotStore.save(snapA4);

        // A5 (fork point)
        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 5, 2));
        chain.mineOnTip();
        String forkPoint = chain.getBestTipHash();

        // A6 (old tip)
        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 1, 3));
        chain.mineOnTip();

        // fork branch
        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 20, 4));
        Block b5 = chain.mineOn(forkPoint, 5L);

        chain.submitTransaction(TestTx.transfer(alice, bob.address(), 3, 5));
        Block b6 = chain.mineOn(b5.getHash(), 5L);

        assertEquals(b6.getHash(), chain.getBestTipHash());

        // expected from snapshot A4 (not A2)
        long expected =
            100
                -10   // A3
                -5    // A5
                -20
                -3;

        assertEquals(expected, chain.getState().balanceOf(alice.address()));
    }

}
