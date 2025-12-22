package demo;

import demo.model.Merkle;

import demo.model.Block;
import demo.model.Crypto;
import demo.model.Transaction;
import org.bouncycastle.math.ec.ECPoint;

import java.math.BigInteger;

/**
 * @author yanfucheng created on 2025-12-19
 */
public class Main {

    public static void main(String[] args) {
        Blockchain bc = new Blockchain(3); // difficulty=3：hash 前 3 个 hex 为 0（demo 级）

        System.out.println("Block1: " + bc.blocks());

        BigInteger alicePrivateKey = Crypto.newPrivateKey();
        ECPoint alicePublicKey = Crypto.publicKeyFromPrivateKey(alicePrivateKey);
        String aliceAddress = Crypto.addressFromPublic(alicePublicKey);

        BigInteger bobPrivateKey = Crypto.newPrivateKey();
        ECPoint bobPublicKey = Crypto.publicKeyFromPrivateKey(bobPrivateKey);
        String bobAddress = Crypto.addressFromPublic(bobPublicKey);

        System.out.println("Alice: " + aliceAddress);
        System.out.println("Bob  : " + bobAddress);

        // faucet
        bc.faucet(aliceAddress, 100);
        System.out.println("State after faucet: " + bc.getState());

        long nonce = 1;
        Transaction transaction1 = buildSignedTx(alicePrivateKey, alicePublicKey, aliceAddress, bobAddress, 25, nonce);
        bc.submitTransaction(transaction1);
        System.out.println("Block mempool: " + bc.getMempool());

        // mine new block and package transactions.
        Block block = bc.mineBlock();
        System.out.println("Mined: " + block);
        System.out.println("State after block1: " + bc.getState());

        Transaction transaction2 = buildSignedTx(alicePrivateKey, alicePublicKey, aliceAddress, bobAddress, 10, nonce + 1);
        bc.submitTransaction(transaction2);
        Block block2 = bc.mineBlock();
        System.out.println("Mined: " + block2);
        System.out.println("State after block2: " + bc.getState());

        // ---- SPV / Merkle proof demo ----
        // pick the first transaction from block1
        Transaction tx = block.getTransactions().get(0);
        String txId = tx.txId();

        // full node builds a Merkle proof
        Merkle.Proof proof = bc.getTxProof(block.getHeight(), txId);

        // light client / verifier checks inclusion using txRoot only
        boolean verified = bc.verifyTxInBlock(block.getHeight(), txId, proof);
        System.out.println("SPV verify tx in block " + block.getHeight() + ": " + verified);

        System.out.println("State: " + bc.getState());
    }

    private static Transaction buildSignedTx(BigInteger fromPrivate, ECPoint fromPublic, String from, String to, long amount, long nonce) {
        String pubHex = Blockchain.pubKeyHex(fromPublic);

        // 注意：签名内容必须与 Transaction.signingHash32() 一致
        var tmp = new Transaction(from, to, amount, nonce, pubHex, "");
        String sig = Crypto.sign(fromPrivate, tmp.signingHash32());
        return new Transaction(from, to, amount, nonce, pubHex, sig);
    }

}
