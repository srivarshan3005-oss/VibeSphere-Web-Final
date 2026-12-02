package com.vibesphere.api.life;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Spring Data repositories for Life Branch. Nested interfaces are picked up by repository scanning. */
public final class LifeRepositories {
    private LifeRepositories() {}

    public interface Journeys extends JpaRepository<LifeJourney, Long> {
        @Query("select j from LifeJourney j where j.id = :id and j.deletedAt is null")
        Optional<LifeJourney> findLive(@Param("id") Long id);

        /** Journeys the user owns or was added to, newest first. Parameterised JPQL: no string concatenation. */
        @Query("select j from LifeJourney j where j.deletedAt is null and (j.ownerId = :uid "
                + "or exists (select 1 from LifeMember m where m.journeyId = j.id and m.userId = :uid)) order by j.updatedAt desc")
        List<LifeJourney> findVisibleTo(@Param("uid") Long uid, Pageable page);

        @Query("select j from LifeJourney j where j.deletedAt is null and j.visibility = 'PUBLIC' "
                + "and lower(j.title) like lower(concat('%', :q, '%')) escape '\\' order by j.updatedAt desc")
        List<LifeJourney> searchPublic(@Param("q") String q, Pageable page);

        @Query("select j from LifeJourney j where j.deletedAt is null and (j.ownerId = :uid "
                + "or exists (select 1 from LifeMember m where m.journeyId = j.id and m.userId = :uid)) "
                + "and lower(j.title) like lower(concat('%', :q, '%')) escape '\\' order by j.updatedAt desc")
        List<LifeJourney> searchMine(@Param("uid") Long uid, @Param("q") String q, Pageable page);
    }

    public interface Members extends JpaRepository<LifeMember, LifeMember.Key> {
        Optional<LifeMember> findByJourneyIdAndUserId(Long journeyId, Long userId);
        List<LifeMember> findByJourneyId(Long journeyId);
    }

    public interface Branches extends JpaRepository<LifeBranch, Long> {
        List<LifeBranch> findByJourneyIdOrderByCreatedAtAsc(Long journeyId);
    }

    public interface Goals extends JpaRepository<LifeGoal, Long> {
        List<LifeGoal> findByJourneyIdOrderByCreatedAtAsc(Long journeyId);
    }

    public interface Milestones extends JpaRepository<LifeMilestone, Long> {
        List<LifeMilestone> findByJourneyIdOrderByCreatedAtAsc(Long journeyId);
    }

    public interface Decisions extends JpaRepository<LifeDecision, Long> {
        List<LifeDecision> findByJourneyIdOrderByCreatedAtAsc(Long journeyId);
    }

    public interface Habits extends JpaRepository<LifeHabit, Long> {
        List<LifeHabit> findByJourneyIdOrderByCreatedAtAsc(Long journeyId);
    }

    public interface Checkins extends JpaRepository<LifeHabitCheckin, LifeHabitCheckin.Key> {
        List<LifeHabitCheckin> findByHabitIdAndDayGreaterThanEqual(Long habitId, LocalDate from);
        List<LifeHabitCheckin> findByHabitId(Long habitId);
    }

    public interface Reflections extends JpaRepository<LifeReflection, Long> {
        /** Entries the viewer may read: everything that is not a private JOURNAL entry, plus the viewer's own. */
        @Query("select r from LifeReflection r where r.journeyId = :jid and (r.authorId = :uid "
                + "or r.kind = 'REFLECTION' or r.sharedWithMembers = true) order by r.createdAt desc")
        List<LifeReflection> findReadable(@Param("jid") Long jid, @Param("uid") Long uid);
    }

    public interface Activities extends JpaRepository<LifeActivity, Long> {
        List<LifeActivity> findByJourneyIdOrderByCreatedAtDesc(Long journeyId, Pageable page);
    }
}
