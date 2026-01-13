package io.toychain.chain;

import io.toychain.chain.client.ConfirmationView;
import io.toychain.chain.header.HeaderChain;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author yanfucheng created on 2025-12-25
 */
public class BlockchainMvp4HeaderOnlyClientTest {

    @Test
    void tx_with_one_confirmation_should_become_untrusted_after_reorg() {
        Blockchain bc = new Blockchain(0);

        // HeaderChain initialized with genesis header
        HeaderChain headerChain = new HeaderChain(bc.genesis().toHeader());
        ConfirmationView view = new ConfirmationView(headerChain, 1); // require 1 confirmation

        var alice = TestKeys.alice();
        var bob = TestKeys.bob();

        bc.faucet(alice.address(), 100);

        // A1: tx included
        var tx = TestTx.transfer(alice, bob.address(), 10, 1);
        bc.submitTransaction(tx);
        Block a1 = bc.mineOnTip();

        // A2, A3: extend chain -> 1 confirmation
        Block a2 = bc.mineOnTip();
        Block a3 = bc.mineOnTip();

        // header-only sync
        headerChain.addHeader(a1.toHeader());
        headerChain.addHeader(a2.toHeader());
        headerChain.addHeader(a3.toHeader());

        // tx should be trusted now (1 confirmation)
        assertTrue(
            view.isTxTrusted(a1.getHash()),
            "tx should be trusted with 1 confirmation"
        );

        // ---- reorg happens ----
        Block b1 = bc.mineOn(bc.genesis().getHash());
        Block b2 = bc.mineOn(b1.getHash());
        Block b3 = bc.mineOn(b2.getHash());
        Block b4 = bc.mineOn(b3.getHash());

        headerChain.addHeader(b1.toHeader());
        headerChain.addHeader(b2.toHeader());
        headerChain.addHeader(b3.toHeader());
        headerChain.addHeader(b4.toHeader());

        // tx should NOT be trusted anymore
        assertFalse(
            view.isTxTrusted(a1.getHash()),
            "tx should become untrusted after reorg"
        );
    }

    @Test
    void tx_with_two_confirmations_should_remain_trusted_after_short_fork() {
        Blockchain bc = new Blockchain(0);

        HeaderChain headerChain = new HeaderChain(bc.genesis().toHeader());
        ConfirmationView view = new ConfirmationView(headerChain, 2); // require 2 confirmations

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

        headerChain.addHeader(a1.toHeader());
        headerChain.addHeader(a2.toHeader());
        headerChain.addHeader(a3.toHeader());

        // tx has 2 confirmations → trusted
        assertTrue(
            view.isTxTrusted(a1.getHash()),
            "tx should be trusted with 2 confirmations"
        );

        // ---- short fork that does NOT beat main chain ----
        Block b1 = bc.mineOn(bc.genesis().getHash());
        Block b2 = bc.mineOn(b1.getHash());

        headerChain.addHeader(b1.toHeader());
        headerChain.addHeader(b2.toHeader());

        // main chain still wins → tx still trusted
        assertTrue(
            view.isTxTrusted(a1.getHash()),
            "tx should remain trusted after short fork"
        );
    }

    @Test
    void deep_reorg_should_invalidate_confirmations_even_after_multiple_blocks() {
        Blockchain bc = new Blockchain(0);

        HeaderChain headerChain = new HeaderChain(bc.genesis().toHeader());
        ConfirmationView view = new ConfirmationView(headerChain, 2);

        var alice = TestKeys.alice();
        var bob = TestKeys.bob();

        bc.faucet(alice.address(), 100);

        var tx = TestTx.transfer(alice, bob.address(), 10, 1);
        bc.submitTransaction(tx);
        Block a1 = bc.mineOnTip();
        Block a2 = bc.mineOnTip();
        Block a3 = bc.mineOnTip();

        headerChain.addHeader(a1.toHeader());
        headerChain.addHeader(a2.toHeader());
        headerChain.addHeader(a3.toHeader());

        // 2 confirmations → trusted
        assertTrue(view.isTxTrusted(a1.getHash()));

        // deep fork beats main chain
        Block b1 = bc.mineOn(bc.genesis().getHash());
        Block b2 = bc.mineOn(b1.getHash());
        Block b3 = bc.mineOn(b2.getHash());
        Block b4 = bc.mineOn(b3.getHash());

        headerChain.addHeader(b1.toHeader());
        headerChain.addHeader(b2.toHeader());
        headerChain.addHeader(b3.toHeader());
        headerChain.addHeader(b4.toHeader());

        // confirmations invalidated
        assertFalse(view.isTxTrusted(a1.getHash()));
    }

}
