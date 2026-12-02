package com.vibesphere.api.worlds;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ScenarioRepository extends JpaRepository<Scenario, Long> {
    List<Scenario> findByWorldIdOrderByCreatedAtAsc(Long worldId);
    Optional<Scenario> findByIdAndWorldId(Long id, Long worldId);
}
