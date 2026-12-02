package com.vibesphere.api.earth;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Spring Data repositories for Mission Earth. */
public final class MeRepositories {
    private MeRepositories() {}

    public interface Missions extends JpaRepository<MeMission, Long> {
        @Query("select m from MeMission m where m.id = :id and m.deletedAt is null")
        Optional<MeMission> findLive(@Param("id") Long id);

        /** Public missions plus those the user owns or belongs to. Empty topic / empty q mean "any". q must be pre-escaped. */
        @Query("select m from MeMission m where m.deletedAt is null and (m.visibility = 'PUBLIC' or m.ownerId = :uid "
                + "or exists (select 1 from MeMember x where x.missionId = m.id and x.userId = :uid)) "
                + "and (:topic = '' or m.topic = :topic) "
                + "and (:q = '' or lower(m.title) like lower(concat('%', :q, '%')) escape '\\') order by m.updatedAt desc")
        List<MeMission> findDiscoverable(@Param("uid") Long uid, @Param("topic") String topic, @Param("q") String q, Pageable page);
    }

    public interface Members extends JpaRepository<MeMember, MeMember.Key> {
        Optional<MeMember> findByMissionIdAndUserId(Long missionId, Long userId);
        List<MeMember> findByMissionId(Long missionId);
        void deleteByMissionIdAndUserId(Long missionId, Long userId);
    }

    public interface Milestones extends JpaRepository<MeMilestone, Long> {
        List<MeMilestone> findByMissionIdOrderByDueDateAscIdAsc(Long missionId);
    }

    public interface Updates extends JpaRepository<MeUpdate, Long> {
        @Query("select u from MeUpdate u where u.missionId = :mid and (:includeHidden = true or u.hidden = false) order by u.createdAt desc")
        List<MeUpdate> findForMission(@Param("mid") Long mid, @Param("includeHidden") boolean includeHidden, Pageable page);
    }

    public interface Evidence extends JpaRepository<MeEvidence, Long> {
        List<MeEvidence> findByMissionIdOrderByCreatedAtDesc(Long missionId);
        List<MeEvidence> findByIdInAndMissionId(Collection<Long> ids, Long missionId);
    }

    public interface Impacts extends JpaRepository<MeImpact, Long> {
        List<MeImpact> findByMissionIdOrderByCreatedAtDesc(Long missionId);
    }

    public interface ImpactEvidenceLinks extends JpaRepository<MeImpactEvidence, MeImpactEvidence.Key> {
        List<MeImpactEvidence> findByImpactId(Long impactId);
        List<MeImpactEvidence> findByEvidenceId(Long evidenceId);
        long countByImpactId(Long impactId);
        void deleteByEvidenceId(Long evidenceId);
    }

    public interface Reviews extends JpaRepository<MeImpactReview, Long> {
        List<MeImpactReview> findByImpactIdOrderByCreatedAtAsc(Long impactId);
    }
}
