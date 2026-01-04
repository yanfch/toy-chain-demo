package demo.model.snapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * @author yanfucheng created on 2025-12-31
 */
public class InMemorySnapshotStore implements SnapshotStore {

    private final List<Snapshot> snapshots = new ArrayList<>();

    @Override
    public void save(Snapshot snapshot) {
        this.snapshots.add(snapshot);
    }

    @Override
    public Snapshot loadLatest() {
        if (snapshots.isEmpty()) {
            return null;
        }
        return snapshots.getLast();
    }

    /**
     * Return all stored snapshots in insertion order (oldest → newest).
     */
    @Override
    public List<Snapshot> loadAll() {
        return Collections.unmodifiableList(snapshots);
    }

}
