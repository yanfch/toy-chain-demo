package demo.model.snapshot;

import java.util.List;

/**
 * @author yanfucheng created on 2025-12-31
 */
public interface SnapshotStore {

    void save(Snapshot snapshot);

    Snapshot loadLatest();

    List<Snapshot> loadAll();

}
