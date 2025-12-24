package demo;

import demo.model.Block;
import demo.model.Merkle;
import demo.model.Transaction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author yanfucheng created on 2025-12-23
 */
public class BlockchainMvp2MerkleTest {

    @Test
    void merkle_proof_should_verify_tx_in_block() {
        Blockchain bc = new Blockchain(0);

        var alice = TestKeys.alice();
        var bob   = TestKeys.bob();

        bc.faucet(alice.address(), 100);

        Transaction tx = TestTx.transfer(alice, bob.address(), 25, 1);
        bc.submitTransaction(tx);
        Block block = bc.mineOnTip();

        Merkle.Proof proof = bc.getTxProof(block.getHash(), tx.txId());

        assertTrue(bc.verifyTxInBlock(block.getHash(), tx.txId(), proof));
    }

    @Test
    void merkle_proof_should_fail_if_tx_tampered() {
        Blockchain bc = new Blockchain(0);

        var alice = TestKeys.alice();
        var bob   = TestKeys.bob();

        bc.faucet(alice.address(), 100);

        Transaction tx = TestTx.transfer(alice, bob.address(), 25, 1);
        Transaction tx1 = TestTx.transfer(alice, bob.address(), 50, 1);
        bc.submitTransaction(tx);
        Block block = bc.mineOnTip();

        Merkle.Proof proof = bc.getTxProof(block.getHash(), tx.txId());

        assertFalse(bc.verifyTxInBlock(block.getHash(), tx1.txId(), proof));
    }

}
