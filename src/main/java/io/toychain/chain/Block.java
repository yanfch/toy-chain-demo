package io.toychain.chain;

import io.toychain.chain.header.BlockHeader;

import java.util.Arrays;
import java.util.List;

/**
 * @author yanfucheng created on 2025-12-19
 */
public class Block {

    private static final String SPLIT = "|";

    private final long height;
    private final String parentHash;
    private final long timestamp;
    private final List<Transaction> transactions;
    private final Merkle.Hash32 txRoot; // hex string of 32 bytes;
    private final long work;

    public long nonce; // for PoW
    public String hash; // cached

    public Block(long height, String parentHash, long timestamp, List<Transaction> transactions, Merkle.Hash32 txRoot, long work) {
        this.height = height;
        this.parentHash = parentHash;
        this.timestamp = timestamp;
        this.transactions = transactions;
        this.txRoot = txRoot;
        this.work = work;
        this.nonce = 0;
        this.hash = "";
    }

    public long getHeight() {
        return height;
    }

    public Merkle.Hash32 getTxRoot() {
        return txRoot;
    }

    public List<Transaction> getTransactions() {
        return transactions;
    }

    public String getParentHash() {
        return parentHash;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public String getHash() {
        return hash;
    }

    public long getWork() {
        return work;
    }

    public String computeHash() {
        String sb = height +
            SPLIT + parentHash +
            SPLIT + timestamp +
            SPLIT + nonce +
            SPLIT + work +
            SPLIT + Arrays.toString(txRoot.bytes());
        return Crypto.sha256Hex(sb);
    }

    public BlockHeader toHeader() {
        // IMPORTANT:
        // Header hash must be EXACTLY the block hash.
        // Do NOT recompute header hash independently.
        if (this.hash == null || this.hash.isEmpty()) {
            throw new IllegalStateException("block hash not computed before toHeader()");
        }
        return new BlockHeader(
            this.hash,
            this.parentHash,
            this.height,
            this.timestamp,
            this.work,
            this.txRoot
        );
    }

    @Override
    public String toString() {
        return "Block{" +
            "height=" + height +
            ", parentHash='" + parentHash + '\'' +
            ", timestamp=" + timestamp +
            ", transactions=" + transactions +
            ", nonce=" + nonce +
            ", hash='" + hash + '\'' +
            '}';
    }
}
