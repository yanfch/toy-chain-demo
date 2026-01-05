package demo;

import demo.model.GenesisConfig;

import demo.model.Merkle;
import demo.model.State;
import demo.model.blockstore.BlockStore;
import demo.model.blockstore.InMemoryBlockStore;
import demo.model.snapshot.ReplayEngine;
import demo.model.snapshot.Snapshot;
import demo.model.snapshot.StateSnapshotter;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * @author yanfucheng created on 2026-01-05
 */
public class BlockchainMvp10BlockStoreTest {

    @Test
    void restart_should_restore_chain_from_blockstore_and_snapshot() {
        // --- 1. Shared BlockStore (simulates disk) ---
        BlockStore blockStore = new InMemoryBlockStore();

        // --- 2. First node instance ---
        GenesisConfig genesisConfig = new GenesisConfig(
            0L,
            1L,
            Merkle.merkleRoot(List.of()),
            "0".repeat(64)
        );
        Blockchain chain1 = new Blockchain(blockStore, 0, 0L, 0, genesisConfig);

        TestKeys.TestAccount alice = TestKeys.alice();
        TestKeys.TestAccount bob = TestKeys.bob();

        // initial balance
        chain1.faucet(alice.address(), 100);

        // A1
        chain1.mineOnTip();

        // tx1
        chain1.submitTransaction(
            TestTx.transfer(alice, bob.address(), 10, 1)
        );
        chain1.mineOnTip(); // A2

        // tx2
        chain1.submitTransaction(
            TestTx.transfer(alice, bob.address(), 20, 2)
        );
        chain1.mineOnTip(); // A3

        String bestTipBeforeRestart = chain1.getBestTipHash();
        State stateBeforeRestart = chain1.getState().copy();

        // --- 3. Take snapshot ---
        StateSnapshotter snapshotter = new StateSnapshotter();
        Snapshot snapshot = snapshotter.take(
            chain1.getBestTipIndex(),
            chain1.getState()
        );

        // --- 4. Simulate node restart ---
        Blockchain chain2 = new Blockchain(blockStore, 0, 0L, 0, genesisConfig);

        // rebuild chain structure from block store
        chain2.loadFromBlockStore();

        // restore snapshot state
        chain2.restoreState(snapshot.toState());

        // replay blocks after snapshot
        ReplayEngine replay = new ReplayEngine();
        replay.replayFrom(chain2, snapshot);

        // --- 5. Assertions ---
        assertEquals(
            bestTipBeforeRestart,
            chain2.getBestTipHash(),
            "best tip should be restored from block store"
        );

        assertEquals(
            stateBeforeRestart.balanceOf(alice.address()),
            chain2.getState().balanceOf(alice.address()),
            "alice balance should be restored"
        );

        assertEquals(
            stateBeforeRestart.balanceOf(bob.address()),
            chain2.getState().balanceOf(bob.address()),
            "bob balance should be restored"
        );
    }

    @Test
    void restart_after_reorg_should_restore_canonical_chain() {
        // --- 1. Shared BlockStore ---
        BlockStore blockStore = new InMemoryBlockStore();

        GenesisConfig genesisConfig = new GenesisConfig(
            0L,
            1L,
            Merkle.merkleRoot(List.of()),
            "0".repeat(64)
        );

        // --- 2. First node instance ---
        Blockchain chain1 = new Blockchain(blockStore, 0, 0L, 0, genesisConfig);

        TestKeys.TestAccount alice = TestKeys.alice();
        TestKeys.TestAccount bob = TestKeys.bob();

        chain1.faucet(alice.address(), 100);

        // A1
        chain1.mineOnTip();

        // A2: alice -> bob (10)
        chain1.submitTransaction(TestTx.transfer(alice, bob.address(), 10, 1));
        chain1.mineOnTip();

        String forkPoint = chain1.getBestTipHash();

        // A3: alice -> bob (10)
        chain1.submitTransaction(TestTx.transfer(alice, bob.address(), 20, 2));
        chain1.mineOnTip();

        String oldBestTip = chain1.getBestTipHash();

        // --- 3. Create heavier fork ---
        // B2 forked from A2
        Blockchain chainFork = chain1; // same chain object, we just mine on old tip

        chainFork.mineOn(forkPoint); // B2
        chainFork.mineOn(chainFork.getBestTipHash()); // B3

        String newBestTip = chainFork.getBestTipHash();

        // sanity: reorg should have happened
        assertEquals(newBestTip, chain1.getBestTipHash());

        State stateBeforeRestart = chain1.getState().copy();

        // --- 4. Take snapshot after reorg ---
        StateSnapshotter snapshotter = new StateSnapshotter();
        Snapshot snapshot = snapshotter.take(
            chain1.getBestTipIndex(),
            chain1.getState()
        );

        // --- 5. Simulate restart ---
        Blockchain chain2 = new Blockchain(blockStore, 0, 0L, 0, genesisConfig);

        chain2.loadFromBlockStore();
        chain2.restoreState(snapshot.toState());

        ReplayEngine replay = new ReplayEngine();
        replay.replayFrom(chain2, snapshot);

        // --- 6. Assertions ---
        assertEquals(
            chain1.getBestTipHash(),
            chain2.getBestTipHash(),
            "canonical tip after restart should match reorged chain"
        );

        assertEquals(
            stateBeforeRestart.balanceOf(alice.address()),
            chain2.getState().balanceOf(alice.address()),
            "alice balance should match after reorg + restart"
        );

        assertEquals(
            stateBeforeRestart.balanceOf(bob.address()),
            chain2.getState().balanceOf(bob.address()),
            "bob balance should match after reorg + restart"
        );
    }

}
