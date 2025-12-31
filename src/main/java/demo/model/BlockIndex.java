package demo.model;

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

}
