package com.vibesphere.api.worlds;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorldItemRepository extends JpaRepository<WorldItem, Long> {
    List<WorldItem> findByWorldIdOrderByCreatedAtDesc(Long worldId);
    Optional<WorldItem> findByIdAndWorldId(Long id, Long worldId);
}
