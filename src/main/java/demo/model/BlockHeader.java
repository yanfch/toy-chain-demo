package demo.model;

/**
 * @author yanfucheng created on 2025-12-25
 */
public class BlockHeader {

    private final String hash;
    private final String prevHash;
    private final long height;

    public BlockHeader(String hash, String prevHash, long height) {
        this.hash = hash;
        this.prevHash = prevHash;
        this.height = height;
    }

    public String getHash() {
        return hash;
    }

    public String getPrevHash() {
        return prevHash;
    }

    public long getHeight() {
        return height;
    }

}
