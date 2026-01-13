package io.toychain.chain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;

/**
 * Merkle Tree (toy implementation)
 * - Leaves: 32-byte hashes (Hash32)
 * - Parent: SHA256(left || right)
 * - If odd number of nodes on a level: duplicate last node
 */
public final class Merkle {

    private Merkle() {}

    /** 32-byte hash wrapper (byte[] length must be 32) */
    public record Hash32(byte[] bytes) {
        public Hash32 {
            if (bytes == null || bytes.length != 32) {
                throw new IllegalArgumentException("Hash32 must be 32 bytes");
            }
            // defensive copy
            bytes = Arrays.copyOf(bytes, 32);
        }
    }

    /** One step in Merkle proof: sibling hash + whether sibling is on the left */
    public record Step(Hash32 sibling, boolean siblingOnLeft) {}

    /** Merkle proof: list of steps from leaf -> root */
    public record Proof(int leafIndex, List<Step> steps) {}

    /** Compute Merkle root from leaf hashes (each leaf is 32 bytes). */
    public static Hash32 merkleRoot(List<Hash32> leaves) {
        if (leaves == null || leaves.isEmpty()) {
            // common convention: root of empty list = SHA256("")
            return new Hash32(Crypto.sha256(new byte[0]));
        }
        List<Hash32> level = new ArrayList<>(leaves);
        int depth = 0;
        while (level.size() > 1) {
            System.out.println("Level " + depth + ":");
            for (int i = 0; i < level.size(); i++) {
                System.out.println("  [" + i + "] " + HexFormat.of().formatHex(level.get(i).bytes()));
            }
            level = parentLevel(level);
            depth++;
        }
        System.out.println("Root: " + HexFormat.of().formatHex(level.get(0).bytes()));
        return level.getFirst();
    }

    /** Build a proof for leafIndex. */
    public static Proof buildProof(List<Hash32> leaves, int leafIndex) {
        if (leaves == null || leaves.isEmpty()) {
            throw new IllegalArgumentException("Cannot build proof for empty leaves");
        }
        if (leafIndex < 0 || leafIndex >= leaves.size()) {
            throw new IllegalArgumentException("leafIndex out of range");
        }

        List<Hash32> level = new ArrayList<>(leaves);
        int idx = leafIndex;
        List<Step> steps = new ArrayList<>();

        while (level.size() > 1) {
            // if odd, duplicate last
            if ((level.size() & 1) == 1) {
                level.add(level.get(level.size() - 1));
            }

            int siblingIdx = (idx ^ 1); // toggles last bit: 0<->1, 2<->3, ...
            boolean siblingOnLeft = (siblingIdx < idx);
            steps.add(new Step(level.get(siblingIdx), siblingOnLeft));

            // move up
            idx = idx / 2;
            level = parentLevel(level);
        }

        return new Proof(leafIndex, List.copyOf(steps));
    }

    /** Verify proof for a leaf hash against expected root. */
    public static boolean verifyProof(Hash32 leaf, Proof proof, Hash32 expectedRoot) {
        Hash32 acc = leaf;
        for (Step step : proof.steps()) {
            acc = step.siblingOnLeft()
                ? parent(step.sibling(), acc)
                : parent(acc, step.sibling());
        }
        return Arrays.equals(acc.bytes(), expectedRoot.bytes());
    }

    // ---------- helpers ----------

    private static List<Hash32> parentLevel(List<Hash32> level) {
        List<Hash32> parents = new ArrayList<>((level.size() + 1) / 2);
        for (int i = 0; i < level.size(); i += 2) {
            Hash32 left = level.get(i);
            Hash32 right = (i + 1 < level.size()) ? level.get(i + 1) : left; // duplicate last
            parents.add(parent(left, right));
        }
        return parents;
    }

    private static Hash32 parent(Hash32 left, Hash32 right) {
        byte[] concat = new byte[64];
        System.arraycopy(left.bytes(), 0, concat, 0, 32);
        System.arraycopy(right.bytes(), 0, concat, 32, 32);
        return new Hash32(Crypto.sha256(concat));
    }

    public static boolean verifyTxInBlock(String txId,
                                          Merkle.Proof proof,
                                          Merkle.Hash32 txRoot) {
        byte[] txHashBytes = HexFormat.of().parseHex(txId);
        Hash32 leaf = new Hash32(txHashBytes);
        return verifyProof(leaf, proof, txRoot);
    }

}