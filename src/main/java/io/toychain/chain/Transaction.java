package io.toychain.chain;

import org.bouncycastle.asn1.sec.SECNamedCurves;
import org.bouncycastle.math.ec.ECPoint;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Objects;

/**
 * @author yanfucheng created on 2025-12-19
 */
public record Transaction(String from, String to, long amount, long nonce, String pubKeyHex, String signature) {

    private static final String SPLIT = "|";

    public byte[] signingHash32() {
        String payload = from + SPLIT + to + SPLIT + amount + SPLIT + nonce;
        return Crypto.sha256(payload.getBytes(StandardCharsets.UTF_8));
    }

    public boolean basicSanity() {
        return amount > 0
            && from != null && to != null
            && pubKeyHex != null && signature != null;
    }

    public String txId() {
        return Crypto.sha256Hex(from + SPLIT + to + SPLIT + amount + SPLIT + nonce + SPLIT + signature);
    }

    @Override
    public String toString() {
        return "Transaction{" +
            "from='" + from + '\'' +
            ", to='" + to + '\'' +
            ", amount=" + amount +
            ", nonce=" + nonce +
            ", pubKeyHex='" + pubKeyHex + '\'' +
            ", signature='" + signature + '\'' +
            '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Transaction that)) return false;
        return Objects.equals(txId(), that.txId());
    }

    @Override
    public int hashCode() {
        return Objects.hash(txId());
    }

    /**
     * pubKeyHex -> ECPoint（secp256k1）
     */
    public ECPoint pubKeyPoint() {
        byte[] enc = HexFormat.of().parseHex(pubKeyHex);
        var curve = SECNamedCurves.getByName("secp256k1").getCurve();
        return curve.decodePoint(enc).normalize();
    }

}
