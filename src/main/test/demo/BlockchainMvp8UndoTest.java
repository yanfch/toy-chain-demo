package demo;

import demo.model.Block;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * @author yanfucheng created on 2025-12-29
 */
public class BlockchainMvp8UndoTest {

    @Test
    void reorg_should_undo_and_redo_state_changes() {
        Blockchain bc = new Blockchain(0);

        var alice = TestKeys.alice();
        var bob = TestKeys.bob();
        var carol = TestKeys.carol();

        bc.faucet(alice.address(), 100);

        // A1: alice -> bob 10
        bc.submitTransaction(
            TestTx.transfer(alice, bob.address(), 10, 1)
        );
        Block a1 = bc.mineOnTip();

        // A2: alice -> bob 10
        bc.submitTransaction(
            TestTx.transfer(alice, bob.address(), 10, 2)
        );
        Block a2 = bc.mineOnTip();

        // 当前主链是 A2
        assertEquals(80, bc.getState().balanceOf(alice.address()));
        assertEquals(20, bc.getState().balanceOf(bob.address()));

        // B2: 从 A1 fork，alice -> carol 20，work 更大
        bc.submitTransaction(
            TestTx.transfer(alice, carol.address(), 20, 3)
        );
        Block b2 = bc.mineOn(a1.getHash(), 5L); // heavier block

        // reorg 后，主链应为 A1 -> B2
        assertEquals(b2.getHash(), bc.getBestTipHash());

        // 核心断言：state 必须被正确 undo + redo
        assertEquals(
            70,
            bc.getState().balanceOf(alice.address()),
            "alice balance should reflect undo(A2) + apply(B2)"
        );

        assertEquals(
            10,
            bc.getState().balanceOf(bob.address()),
            "bob balance should be reverted to after A1"
        );

        assertEquals(
            20,
            bc.getState().balanceOf(carol.address()),
            "carol should receive funds from B2"
        );
    }

    @Test
    void deep_reorg_should_undo_and_redo_multiple_blocks() {
        Blockchain bc = new Blockchain(0);

        TestKeys.TestAccount alice = TestKeys.alice();
        TestKeys.TestAccount bob = TestKeys.bob();
        TestKeys.TestAccount carol = TestKeys.carol();

        bc.faucet(alice.address(), 100);

        bc.submitTransaction(TestTx.transfer(alice, bob.address(), 10, 1));
        Block a1 = bc.mineOnTip();
        bc.submitTransaction(TestTx.transfer(alice, bob.address(), 10, 2));
        Block a2 = bc.mineOnTip();
        bc.submitTransaction(TestTx.transfer(alice, bob.address(), 10, 3));
        Block a3 = bc.mineOnTip();

        assertEquals(70, bc.getState().balanceOf(alice.address()));
        assertEquals(30, bc.getState().balanceOf(bob.address()));

        // fork at a1
        bc.submitTransaction(TestTx.transfer(alice, carol.address(), 20, 4));
        Block b2 = bc.mineOn(a1.getHash(), 5L);
        bc.submitTransaction(TestTx.transfer(alice, carol.address(), 10, 5));
        Block b3 = bc.mineOn(b2.getHash(), 5L);

        assertEquals(b3.getHash(), bc.getBestTipHash());
        assertEquals(60, bc.getState().balanceOf(alice.address()));
        assertEquals(10, bc.getState().balanceOf(bob.address()));
        assertEquals(30, bc.getState().balanceOf(carol.address()));
    }

    @Test
    void longer_chain_should_win_when_cumulative_work_is_equal() {
        Blockchain bc = new Blockchain(0);

        // ----- chain A: length 3, work = 1 each -----
        Block a1 = bc.mineOnTip(); // work = 1
        Block a2 = bc.mineOnTip(); // work = 1
        Block a3 = bc.mineOnTip(); // work = 1

        String tipA = bc.getBestTipHash();
        assertEquals(3L, bc.getScore(tipA), "chain A cumulative work should be 3");

        // ----- fork chain B: length 2, work = 1.5 each (total also 3) -----
        // use integer work, so simulate equal cumulative work
        Block b1 = bc.mineOn(bc.genesis().getHash(), 1L);
        Block b2 = bc.mineOn(b1.getHash(), 2L); // total work = 3

        String tipB = b2.getHash();
        assertEquals(3L, bc.getScore(tipB), "chain B cumulative work should be 3");

        // ----- assertion -----
        // when cumulative work is equal, longer chain should win
        assertEquals(
            tipA,
            bc.getBestTipHash(),
            "when cumulative work is equal, longer chain should remain best"
        );
    }

}
