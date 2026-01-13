package io.toychain.chain;

/**
 * @author yanfucheng created on 2025-12-28
 */
public class BlockIndex {

    private final String hash;
    private final String parentHash;
    private final long height;
    private final long cumulativeWork;
    private final BlockIndex parent;

    private UndoLog undo;

    public BlockIndex(
        String hash,
        String parentHash,
        long height,
        long cumulativeWork,
        BlockIndex parent
    ) {
        this.hash = hash;
        this.parentHash = parentHash;
        this.height = height;
        this.cumulativeWork = cumulativeWork;
        this.parent = parent;
    }

    public String hash() {
        return hash;
    }

    public String parentHash() {
        return parentHash;
    }

    public long height() {
        return height;
    }

    public long cumulativeWork() {
        return cumulativeWork;
    }

    public BlockIndex parent() {
        return parent;
    }

    public UndoLog undo() {
        return undo;
    }

    public void setUndo(UndoLog undo) {
        this.undo = undo;
    }

    public boolean isAncestorOf(BlockIndex other) {
        BlockIndex cur = other;
        while (cur != null) {
            if (cur == this) {
                return true;
            }
            cur = cur.parent();
        }
        return false;
    }

    public int distanceTo(BlockIndex other) {
        int distance = 0;
        BlockIndex cur = other;

        while (cur != null) {
            if (cur == this) {
                return distance;
            }
            cur = cur.parent();
            distance++;
        }
        return -1;
    }

}
