package io.github.rosinarasto.sync.demo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DemoWeightRepository extends JpaRepository<DemoWeightEntity, Long> {

    List<DemoWeightEntity> findTop12ByOrderByMeasuredAtDesc();
}

