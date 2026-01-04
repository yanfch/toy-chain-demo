package demo.model.snapshot;

/**
 * @author yanfucheng created on 2025-12-31
 */
public class InMemorySnapshotStore implements SnapshotStore {

    private Snapshot latest;

    @Override
    public void save(Snapshot snapshot) {
        this.latest = snapshot;
    }

    @Override
    public Snapshot loadLatest() {
        return latest;
    }

}
