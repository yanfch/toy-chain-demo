package io.toychain.chain.header;
/**
  * @author yanfucheng created on 2026-01-12
  */
public class HeaderIndex {

    private final BlockHeader header;
    private final HeaderIndex parent;
    private final long cumulativeWork;

    public HeaderIndex(BlockHeader header, HeaderIndex parent) {
        this.header = header;
        this.parent = parent;
        this.cumulativeWork = (parent == null ? 0 : parent.cumulativeWork) + header.getWork();
    }

    public BlockHeader getHeader() {
        return header;
    }

    public HeaderIndex getParent() {
        return parent;
    }

    public long getCumulativeWork() {
        return cumulativeWork;
    }
}
