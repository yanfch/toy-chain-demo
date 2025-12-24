package demo;

import demo.model.Transaction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * @author yanfucheng created on 2025-12-23
 */
public class BlockchainMvp1Test {

    @Test
    void faucet_and_single_tx_should_update_state() {
        Blockchain bc = new Blockchain(0);

        var alice = TestKeys.alice();
        var bob   = TestKeys.bob();

        bc.faucet(alice.address(), 100);

        Transaction tx = TestTx.transfer(alice, bob.address(), 30, 1);
        bc.submitTransaction(tx);
        bc.mineOnTip();

        assertEquals(70, bc.getState().balanceOf(alice.address()));
        assertEquals(30, bc.getState().balanceOf(bob.address()));
    }

}
