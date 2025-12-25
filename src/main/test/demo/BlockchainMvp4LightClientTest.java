package demo;

import demo.model.Block;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author yanfucheng created on 2025-12-25
 */
public class BlockchainMvp4LightClientTest {

    @Test
    void tx_with_one_confirmation_should_become_untrusted_after_reorg() {
        Blockchain bc = new Blockchain(0);
        LightClient lc = new LightClient(1); // require 1 confirmation

        var alice = TestKeys.alice();
        var bob = TestKeys.bob();

        bc.faucet(alice.address(), 100);

        // A1: tx included
        var tx = TestTx.transfer(alice, bob.address(), 10, 1);
        bc.submitTransaction(tx);
        Block a1 = bc.mineOnTip();

        // A2: extend chain -> 1 confirmation
        Block a2 = bc.mineOnTip();

        // Light client sees headers
        lc.onNewBlockHeader(a1.header());
        lc.onNewBlockHeader(a2.header());

        // tx should be trusted now (1 confirmation)
        assertTrue(
            lc.isTxTrusted(tx.txId(), a1.getHash()),
            "tx should be trusted with 1 confirmation"
        );

        // ---- reorg happens ----

        // fork from genesis
        Block b1 = bc.mineOn(bc.genesis().getHash());
        Block b2 = bc.mineOn(b1.getHash());
        Block b3 = bc.mineOn(b2.getHash()); // longer chain

        // light client sees new headers
        lc.onNewBlockHeader(b1.header());
        lc.onNewBlockHeader(b2.header());
        lc.onNewBlockHeader(b3.header());

        // tx should NOT be trusted anymore
        assertFalse(
            lc.isTxTrusted(tx.txId(), a1.getHash()),
            "tx should become untrusted after reorg"
        );
    }

    @Test
    void tx_with_two_confirmations_should_remain_trusted_after_short_fork() {
        Blockchain bc = new Blockchain(0);
        LightClient lc = new LightClient(2); // require 2 confirmations

        var alice = TestKeys.alice();
        var bob = TestKeys.bob();

        bc.faucet(alice.address(), 100);

        // A1: tx included
        var tx = TestTx.transfer(alice, bob.address(), 10, 1);
        bc.submitTransaction(tx);
        Block a1 = bc.mineOnTip();

        // A2, A3: extend main chain
        Block a2 = bc.mineOnTip();
        Block a3 = bc.mineOnTip();

        // Light client sees main chain headers
        lc.onNewBlockHeader(a1.header());
        lc.onNewBlockHeader(a2.header());
        lc.onNewBlockHeader(a3.header());

        // tx has 2 confirmations → trusted
        assertTrue(
            lc.isTxTrusted(tx.txId(), a1.getHash()),
            "tx should be trusted with 2 confirmations"
        );

        // ---- short fork that does NOT beat main chain ----

        Block b1 = bc.mineOn(bc.genesis().getHash());
        Block b2 = bc.mineOn(b1.getHash());

        lc.onNewBlockHeader(b1.header());
        lc.onNewBlockHeader(b2.header());

        // main chain still wins → tx still trusted
        assertTrue(
            lc.isTxTrusted(tx.txId(), a1.getHash()),
            "tx should remain trusted after short fork"
        );
    }

}
