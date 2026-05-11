package io.github.rosinarasto.sync.demo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DemoSyncEventRepository extends JpaRepository<DemoSyncEventEntity, Long> {

    List<DemoSyncEventEntity> findTop30ByOrderByOccurredAtDesc();
}

