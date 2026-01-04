package demo;

import demo.model.State;
import demo.model.snapshot.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * @author yanfucheng created on 2025-12-31
 */
public class BlockchainMvp9SnapshotTest {

    @Test
    void restart_should_restore_state_from_snapshot_and_blocks() {
        // --- 1. 原始运行中的区块链 ---
        Blockchain chain = new Blockchain(0);

        TestKeys.TestAccount alice = TestKeys.alice();
        TestKeys.TestAccount bob = TestKeys.bob();

        chain.faucet(alice.address(), 100);
        chain.mineOnTip(); // block 1

        chain.submitTransaction(
            TestTx.transfer(alice, bob.address(), 30, 1)
        );
        chain.mineOnTip(); // block 2

        chain.submitTransaction(
            TestTx.transfer(bob, alice.address(), 10, 1)
        );
        chain.mineOnTip(); // block 3

        State stateBefore = chain.getState().copy();
        String bestTipHashBefore = chain.getBestTipHash();

        // --- 2. 拍 snapshot ---
        SnapshotStore store = new InMemorySnapshotStore();
        StateSnapshotter snapshotter = new StateSnapshotter();

        Snapshot snapshot = snapshotter.take(
            chain.getBestTipIndex(),
            chain.getState()
        );
        store.save(snapshot);

        // --- 3. 模拟重启：新建 Blockchain ---
        Blockchain restarted = new Blockchain(0);

        // ⚠️ 注意：blocks/index 应该是同一批数据
        // MVP9 阶段我们假设 blocks 是持久的（或复用）
        restarted.importBlocksFrom(chain);

        // --- 4. 从 snapshot + replay 恢复 ---
        Snapshot loaded = store.loadLatest();
        assertNotNull(loaded);

        ReplayEngine replay = new ReplayEngine();
        replay.replayFrom(restarted, loaded);

        // --- 5. 断言：state 完全一致 ---
        State stateAfter = restarted.getState();

        assertEquals(
            stateBefore.balanceOf(alice.address()),
            stateAfter.balanceOf(alice.address()),
            "alice balance mismatch after restart"
        );

        assertEquals(
            stateBefore.balanceOf(bob.address()),
            stateAfter.balanceOf(bob.address()),
            "bob balance mismatch after restart"
        );

        assertEquals(
            stateBefore.nonceOf(alice.address()),
            stateAfter.nonceOf(alice.address()),
            "alice nonce mismatch after restart"
        );

        assertEquals(
            stateBefore.nonceOf(bob.address()),
            stateAfter.nonceOf(bob.address()),
            "bob nonce mismatch after restart"
        );

        assertEquals(
            bestTipHashBefore,
            restarted.getBestTipHash(),
            "bestTip hash mismatch after restart"
        );
    }

    @Test
    void snapshot_replay_should_start_strictly_after_snapshot_height() {
        // --- 1. 原始运行中的区块链 ---
        Blockchain chain = new Blockchain(0);

        TestKeys.TestAccount alice = TestKeys.alice();
        TestKeys.TestAccount bob = TestKeys.bob();

        chain.faucet(alice.address(), 100);
        chain.mineOnTip(); // block 1 (faucet block)

        // B2: +10
        chain.submitTransaction(
            TestTx.transfer(alice, bob.address(), 10, 1)
        );
        chain.mineOnTip();

        // B3: +20  ← snapshot
        chain.submitTransaction(
            TestTx.transfer(alice, bob.address(), 20, 2)
        );
        chain.mineOnTip();

        // --- 2. 拍 snapshot（注意：不是 tip） ---
        SnapshotStore store = new InMemorySnapshotStore();
        StateSnapshotter snapshotter = new StateSnapshotter();

        Snapshot snapshot = snapshotter.take(
            chain.getBestTipIndex(), // height = B3
            chain.getState()
        );
        store.save(snapshot);

        // B4: +30
        chain.submitTransaction(
            TestTx.transfer(alice, bob.address(), 30, 3)
        );
        chain.mineOnTip();

        // B5: +40
        chain.submitTransaction(
            TestTx.transfer(alice, bob.address(), 40, 4)
        );
        chain.mineOnTip();

        // 最终正确余额（作为 oracle）
        long expectedBalance = chain.getState().balanceOf(alice.address());

        // --- 3. 模拟重启 ---
        Blockchain restarted = new Blockchain(0);
        restarted.importBlocksFrom(chain);

        // --- 4. snapshot + replay ---
        Snapshot loaded = store.loadLatest();
        assertNotNull(loaded);

        ReplayEngine replay = new ReplayEngine();
        replay.replayFrom(restarted, loaded);

        // --- 5. 断言：必须只 replay snapshot 之后的 block ---
        assertEquals(
            expectedBalance,
            restarted.getState().balanceOf(alice.address()),
            "replay must start strictly after snapshot height"
        );
    }

    @Test
    void snapshot_reorg_should_fallback_to_latest_ancestor_snapshot() {
        // --- 1. Build original chain ---
        Blockchain chain = new Blockchain(0);

        TestKeys.TestAccount alice = TestKeys.alice();
        TestKeys.TestAccount bob = TestKeys.bob();

        chain.faucet(alice.address(), 100);
        chain.mineOnTip(); // A1

        // A2
        chain.submitTransaction(
            TestTx.transfer(alice, bob.address(), 10, 1)
        );
        chain.mineOnTip();

        // --- 2. Take first snapshot at A2 ---
        SnapshotStore store = new InMemorySnapshotStore();
        StateSnapshotter snapshotter = new StateSnapshotter();

        Snapshot snapshotA2 = snapshotter.take(
            chain.getBestTipIndex(),
            chain.getState()
        );
        store.save(snapshotA2);

        // A3 (will become forked later)
        chain.submitTransaction(
            TestTx.transfer(alice, bob.address(), 10, 2)
        );
        chain.mineOnTip();

        // --- 3. Take second snapshot at A3 (fork snapshot) ---
        Snapshot snapshotA3 = snapshotter.take(
            chain.getBestTipIndex(),
            chain.getState()
        );
        store.save(snapshotA3);

        // --- 4. Create heavier fork from A2 ---
        String forkPoint = snapshotA2.getBlockHash();

        // B3
        chain.mineOn(forkPoint, 3L);
        // B4
        chain.mineOn(chain.getBestTipHash(), 3L);

        // At this point, B-chain should be bestTip
        String canonicalTip = chain.getBestTipHash();

        // --- 5. Simulate restart ---
        Blockchain restarted = new Blockchain(0);
        restarted.importBlocksFrom(chain);

        // --- 6. Replay using snapshot fallback ---
        ReplayEngine replay = new ReplayEngine();

        // selector logic is expected inside replay
        replay.replayFrom(restarted, store);

        // --- 7. Verify state matches canonical chain ---
        assertEquals(
            canonicalTip,
            restarted.getBestTipHash(),
            "bestTip after restart must follow canonical chain"
        );

        assertEquals(
            chain.getState().balanceOf(alice.address()),
            restarted.getState().balanceOf(alice.address()),
            "state must be restored using ancestor snapshot fallback"
        );
    }
}