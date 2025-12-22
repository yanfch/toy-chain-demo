package demo;

import demo.model.Crypto;
import demo.model.Merkle;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;

/**
  * @author yanfucheng created on 2025-12-19
  */
public class MerkleDemo {
    public static void main(String[] args) {
        // 4 leaves (模拟 4 笔交易的 txHash)
        List<Merkle.Hash32> leaves = List.of(
            new Merkle.Hash32(Crypto.sha256("tx1".getBytes(StandardCharsets.UTF_8))),
            new Merkle.Hash32(Crypto.sha256("tx2".getBytes(StandardCharsets.UTF_8))),
            new Merkle.Hash32(Crypto.sha256("tx3".getBytes(StandardCharsets.UTF_8))),
            new Merkle.Hash32(Crypto.sha256("tx4".getBytes(StandardCharsets.UTF_8)))
        );

        var root = Merkle.merkleRoot(leaves);
        System.out.println("root: " + HexFormat.of().formatHex(root.bytes()));

        int idx = 2; // 证明 tx3 在 root 里
        var proof = Merkle.buildProof(leaves, idx);
        boolean ok = Merkle.verifyProof(leaves.get(idx), proof, root);
        System.out.println("proof ok? " + ok);

        // 篡改 leaf，再验证应该失败
        var badLeaf = new Merkle.Hash32(Crypto.sha256("tx3-tampered".getBytes(StandardCharsets.UTF_8)));
        boolean bad = Merkle.verifyProof(badLeaf, proof, root);
        System.out.println("tampered ok? " + bad);
    }
}
