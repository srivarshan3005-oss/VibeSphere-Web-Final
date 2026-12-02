package com.vibesphere.api.worlds;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorldEvidenceRepository extends JpaRepository<WorldEvidence, Long> {
    List<WorldEvidence> findByWorldIdOrderByCreatedAtDesc(Long worldId);
    Optional<WorldEvidence> findByIdAndWorldId(Long id, Long worldId);
}
