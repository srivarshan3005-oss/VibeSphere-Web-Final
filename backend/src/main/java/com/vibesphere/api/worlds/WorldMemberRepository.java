package com.vibesphere.api.worlds;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorldMemberRepository extends JpaRepository<WorldMember, WorldMember.Key> {
    Optional<WorldMember> findByWorldIdAndUserId(Long worldId, Long userId);
    List<WorldMember> findByWorldId(Long worldId);
    void deleteByWorldIdAndUserId(Long worldId, Long userId);
}
