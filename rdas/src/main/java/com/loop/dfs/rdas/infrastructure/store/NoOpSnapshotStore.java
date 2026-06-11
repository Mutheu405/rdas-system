package com.loop.dfs.rdas.infrastructure.store;

import com.loop.dfs.rdas.application.port.SnapshotStore;
import com.loop.dfs.rdas.domain.model.ReferenceDataSnapshot;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Fallback snapshot store used when Redis is disabled. There is no shared L2:
 * each instance maintains only its own in-memory snapshot.
 */
@Component
@ConditionalOnProperty(name = "rdas.redis.enabled", havingValue = "false", matchIfMissing = true)
public class NoOpSnapshotStore implements SnapshotStore {

    @Override
    public Optional<ReferenceDataSnapshot> load() {
        return Optional.empty();
    }

    @Override
    public void save(ReferenceDataSnapshot snapshot) {
        // no shared store; in-memory snapshot in ReferenceDataService is the only copy
    }

    @Override
    public boolean isShared() {
        return false;
    }
}
