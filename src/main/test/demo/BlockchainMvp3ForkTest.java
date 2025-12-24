package demo;

import demo.model.Block;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * @author yanfucheng created on 2025-12-23
 */
public class BlockchainMvp3ForkTest {

    @Test
    void longer_fork_should_trigger_reorg_and_state_switch() {
        Blockchain bc = new Blockchain(0);

        var alice = TestKeys.alice();
        var bob   = TestKeys.bob();

        bc.faucet(alice.address(), 100);
        bc.faucet(bob.address(), 100);

        // A1
        bc.submitTransaction(TestTx.transfer(alice, bob.address(), 10, 1));
        Block a1 = bc.mineOnTip();

        // A2
        bc.submitTransaction(TestTx.transfer(alice, bob.address(), 10, 2));
        Block a2 = bc.mineOnTip();

        long stateAfterA2 = bc.getState().balanceOf(alice.address());

        // fork from A1: use Bob to avoid nonce conflict on current best chain
        bc.submitTransaction(TestTx.transfer(bob, alice.address(), 50, 1));
        Block b2 = bc.mineOn(a1.getHash());

        // extend fork with an empty block (no tx), just to make the fork longer
        Block b3 = bc.mineOn(b2.getHash());

        // reorg happened
        assertEquals(b3.getHash(), bc.tip().getHash());

        // state should reflect fork chain, not A2
        assertNotEquals(stateAfterA2, bc.getState().balanceOf(alice.address()));
    }

}
