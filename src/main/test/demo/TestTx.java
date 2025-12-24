package demo;

import demo.model.Crypto;
import demo.model.Transaction;
import org.bouncycastle.math.ec.ECPoint;

/**
 * @author yanfucheng created on 2025-12-23
 */
public class TestTx {

    public static Transaction transfer(TestKeys.TestAccount from, String to, long amount, long nonce) {
        String pubHex = Blockchain.pubKeyHex(from.publicKey());
        var tmp = new Transaction(from.address(), to, amount, nonce, pubHex, "");
        String sig = Crypto.sign(from.privateKey(), tmp.signingHash32());
        return new Transaction(from.address(), to, amount, nonce, pubHex, sig);
    }

}
