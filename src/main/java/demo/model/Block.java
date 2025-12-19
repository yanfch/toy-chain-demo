package demo.model;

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
    public long nonce; // for PoW
    public String hash; // cached

    public Block(long height, String parentHash, long timestamp, List<Transaction> transactions) {
        this.height = height;
        this.parentHash = parentHash;
        this.timestamp = timestamp;
        this.transactions = transactions;
        this.nonce = 0;
        this.hash = "";
    }

    public long getHeight() {
        return height;
    }

    public String getHash() {
        return hash;
    }

    public List<Transaction> getTransactions() {
        return transactions;
    }

    public String computeHash() {
        StringBuilder sb = new StringBuilder();
        sb.append(height).append(SPLIT).append(parentHash).append(SPLIT).append(timestamp).append(SPLIT).append(nonce);
        for (Transaction tx : transactions) {
            sb.append(SPLIT).append(tx.txId());
        }
        return Crypto.sha256Hex(sb.toString());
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
