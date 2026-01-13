package io.toychain.chain;

import org.bouncycastle.asn1.sec.SECNamedCurves;
import org.bouncycastle.asn1.x9.X9ECParameters;
import org.bouncycastle.crypto.digests.SHA256Digest;
import org.bouncycastle.crypto.params.ECDomainParameters;
import org.bouncycastle.crypto.params.ECPrivateKeyParameters;
import org.bouncycastle.crypto.params.ECPublicKeyParameters;
import org.bouncycastle.crypto.signers.ECDSASigner;
import org.bouncycastle.crypto.signers.HMacDSAKCalculator;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.math.ec.ECPoint;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.Security;
import java.util.HexFormat;

/**
 * @author yanfucheng created on 2025-12-19
 */
public class Crypto {

    private Crypto() {
    }

    static {
        Security.addProvider(new BouncyCastleProvider());
    }

    private static final X9ECParameters CURVE = SECNamedCurves.getByName("secp256k1");
    private static final ECDomainParameters DOMAIN = new ECDomainParameters(CURVE.getCurve(), CURVE.getG(), CURVE.getN(), CURVE.getH());

    public static byte[] sha256(byte[] input) {
        SHA256Digest d = new SHA256Digest();
        d.update(input, 0,  input.length);
        byte[] out = new byte[32];
        d.doFinal(out, 0);
        return out;
    }

    public static String sha256Hex(String input) {
        return HexFormat.of().formatHex(sha256(input.getBytes(StandardCharsets.UTF_8)));
    }

    public static BigInteger newPrivateKey() {
        byte[] b = new byte[32];
        new SecureRandom().nextBytes(b);
        return new BigInteger(1, b).mod(CURVE.getN());
    }

    public static ECPoint publicKeyFromPrivateKey(BigInteger privateKey) {
        return CURVE.getG().multiply(privateKey).normalize();
    }

    public static String addressFromPublic(ECPoint pub) {
        byte[] pubCompressed = pub.getEncoded(true);
        byte[] h = sha256(pubCompressed);
        byte[] addr = new byte[20];
        System.arraycopy(h, 0, addr, 0, 20);
        return HexFormat.of().formatHex(addr);
    }

    public static String sign(BigInteger privateKey, byte[] msg32) {
        var signer = new ECDSASigner(new HMacDSAKCalculator(new org.bouncycastle.crypto.digests.SHA256Digest()));
        signer.init(true, new ECPrivateKeyParameters(privateKey, DOMAIN));
        BigInteger[] sig = signer.generateSignature(msg32);

        byte[] r = toFixed32(sig[0]);
        byte[] s = toFixed32(sig[1]);
        byte[] out = new byte[64];
        System.arraycopy(r, 0, out, 0, 32);
        System.arraycopy(s, 0, out, 32, 32);
        return HexFormat.of().formatHex(out);
    }

    public static boolean verify(ECPoint publicKey, byte[] msg32, String sigHex) {
        byte[] sig = HexFormat.of().parseHex(sigHex);
        if (sig.length != 64) return false;

        BigInteger r = new BigInteger(1, slice(sig, 0, 32));
        BigInteger s = new BigInteger(1, slice(sig, 32, 32));

        var verifier = new ECDSASigner();
        verifier.init(false, new ECPublicKeyParameters(publicKey, DOMAIN));
        return verifier.verifySignature(msg32, r, s);
    }

    private static byte[] slice(byte[] b, int off, int len) {
        byte[] out = new byte[len];
        System.arraycopy(b, off, out, 0, len);
        return out;
    }

    private static byte[] toFixed32(BigInteger x) {
        byte[] raw = x.toByteArray();
        byte[] out = new byte[32];
        // raw 可能 33 bytes（带符号位），或更短
        int start = Math.max(0, raw.length - 32);
        int copyLen = Math.min(32, raw.length);
        System.arraycopy(raw, start, out, 32 - copyLen, copyLen);
        return out;
    }

}
