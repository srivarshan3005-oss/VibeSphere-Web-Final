package com.vibesphere.api.worlds;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface WorldRepository extends JpaRepository<World, Long> {
    /** Worlds the user owns, or has been added to as a member, that are not deleted. */
    @Query("select w from World w where w.deletedAt is null and (w.owner.id = :uid or w.id in "
         + "(select m.worldId from WorldMember m where m.userId = :uid))")
    Page<World> findAccessible(@Param("uid") Long uid, Pageable pageable);

    @Query("select w from World w where w.id = :id and w.deletedAt is null")
    Optional<World> findLive(@Param("id") Long id);

    /** Public worlds for the explore page. */
    @Query("select w from World w where w.deletedAt is null and w.visibility = 'PUBLIC' order by w.updatedAt desc")
    Page<World> findPublic(Pageable pageable);
}
