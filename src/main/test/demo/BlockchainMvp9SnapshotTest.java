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
}
