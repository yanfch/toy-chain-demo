package io.toychain.chain.header;

import io.toychain.chain.Merkle;

/**
  * @author yanfucheng created on 2026-01-12
  */
public class BlockHeader {

    private final String hash;
    private final String parentHash;
    private final long height;
    private final long timestamp;
    private final long work;
    private final Merkle.Hash32 txRoot;

    public BlockHeader(
        String hash,
        String parentHash,
        long height,
        long timestamp,
        long work,
        Merkle.Hash32 txRoot
    ) {
        if (hash == null || hash.isEmpty()) {
            throw new IllegalArgumentException("BlockHeader hash must be provided (must equal Block.hash)");
        }
        this.hash = hash;
        this.parentHash = parentHash;
        this.height = height;
        this.timestamp = timestamp;
        this.work = work;
        this.txRoot = txRoot;
    }

    public String getHash() {
        return hash;
    }

    public String getParentHash() {
        return parentHash;
    }

    public long getHeight() {
        return height;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public long getWork() {
        return work;
    }

    public Merkle.Hash32 getTxRoot() {
        return txRoot;
    }
}
