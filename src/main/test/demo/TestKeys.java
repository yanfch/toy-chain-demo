package demo;

import demo.model.Crypto;
import org.bouncycastle.math.ec.ECPoint;
import java.math.BigInteger;

/**
 * @author yanfucheng created on 2025-12-23
 */
public class TestKeys {

    public record TestAccount(
        BigInteger privateKey,
        ECPoint publicKey,
        String address
    ) {}

    // Deterministic test accounts
    public static TestAccount alice() {
        return fromPrivateKeyHex("1");
    }

    public static TestAccount bob() {
        return fromPrivateKeyHex("2");
    }

    public static TestAccount carol() {
        return fromPrivateKeyHex("3");
    }

    public static TestAccount fromPrivateKeyHex(String hex) {
        BigInteger privateKey = new BigInteger(hex, 16);
        ECPoint pub = Crypto.publicKeyFromPrivateKey(privateKey);
        String address = Crypto.addressFromPublic(pub);
        return new TestAccount(privateKey, pub, address);
    }

}
