package com.vibesphere.api.worlds;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorldVersionRepository extends JpaRepository<WorldVersion, Long> {
    List<WorldVersion> findByWorldIdAndScenarioIdIsNullOrderByVersionDesc(Long worldId);
    List<WorldVersion> findByScenarioIdOrderByVersionDesc(Long scenarioId);
    Optional<WorldVersion> findByWorldIdAndScenarioIdIsNullAndVersion(Long worldId, int version);
    Optional<WorldVersion> findByScenarioIdAndVersion(Long scenarioId, int version);
}
