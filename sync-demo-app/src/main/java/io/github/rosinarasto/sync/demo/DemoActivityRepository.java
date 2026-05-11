package io.github.rosinarasto.sync.demo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface DemoActivityRepository extends JpaRepository<DemoActivityEntity, Long> {

    long countByAthleteId(Long athleteId);

    boolean existsByAthleteIdAndExternalId(Long athleteId, String externalId);

    List<DemoActivityEntity> findByAthleteIdAndExternalIdIn(Long athleteId, Collection<String> externalIds);

    List<DemoActivityEntity> findTop12ByOrderByStartedAtDesc();
}
