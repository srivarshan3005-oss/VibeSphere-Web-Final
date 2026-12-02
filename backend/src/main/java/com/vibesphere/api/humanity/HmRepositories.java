package com.vibesphere.api.humanity;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Spring Data repositories for Humanity Mind. */
public final class HmRepositories {
    private HmRepositories() {}

    public interface Spaces extends JpaRepository<HmSpace, Long> {
        @Query("select s from HmSpace s where s.id = :id and s.deletedAt is null")
        Optional<HmSpace> findLive(@Param("id") Long id);

        /** Public spaces plus spaces the user owns or belongs to. Optional topic filter (empty string = any). */
        @Query("select s from HmSpace s where s.deletedAt is null and (s.visibility = 'PUBLIC' or s.ownerId = :uid "
                + "or exists (select 1 from HmMember m where m.spaceId = s.id and m.userId = :uid)) "
                + "and (:topic = '' or s.topic = :topic) order by s.updatedAt desc")
        List<HmSpace> findDiscoverable(@Param("uid") Long uid, @Param("topic") String topic, Pageable page);

        @Query("select s from HmSpace s where s.deletedAt is null and (s.visibility = 'PUBLIC' or s.ownerId = :uid "
                + "or exists (select 1 from HmMember m where m.spaceId = s.id and m.userId = :uid)) "
                + "and lower(s.title) like lower(concat('%', :q, '%')) escape '\\' order by s.updatedAt desc")
        List<HmSpace> searchSpaces(@Param("uid") Long uid, @Param("q") String q, Pageable page);
    }

    public interface Members extends JpaRepository<HmMember, HmMember.Key> {
        Optional<HmMember> findBySpaceIdAndUserId(Long spaceId, Long userId);
        List<HmMember> findBySpaceId(Long spaceId);
    }

    public interface Entries extends JpaRepository<HmEntry, Long> {
        /** Entries of a space; hidden ones are included only when includeHidden is true (moderators). */
        @Query("select e from HmEntry e where e.spaceId = :sid and (:includeHidden = true or e.hidden = false) "
                + "and (:kind = '' or e.kind = :kind) order by e.createdAt desc")
        List<HmEntry> findInSpace(@Param("sid") Long sid, @Param("includeHidden") boolean includeHidden, @Param("kind") String kind, Pageable page);

        /** Title/body search across spaces the user may see; hidden entries never appear. */
        @Query("select e from HmEntry e where e.hidden = false and exists (select 1 from HmSpace s where s.id = e.spaceId "
                + "and s.deletedAt is null and (s.visibility = 'PUBLIC' or s.ownerId = :uid "
                + "or exists (select 1 from HmMember m where m.spaceId = s.id and m.userId = :uid))) "
                + "and (lower(e.title) like lower(concat('%', :q, '%')) escape '\\' or lower(e.body) like lower(concat('%', :q, '%')) escape '\\') "
                + "order by e.createdAt desc")
        List<HmEntry> searchVisible(@Param("uid") Long uid, @Param("q") String q, Pageable page);

        @Query("select count(e) from HmEntry e where e.spaceId = :sid and e.kind = 'PROPOSAL' and e.status = 'OPEN' and e.hidden = false")
        long countOpenProposals(@Param("sid") Long sid);

        long countByAuthorId(Long authorId);
    }

    public interface Comments extends JpaRepository<HmComment, Long> {
        @Query("select c from HmComment c where c.entryId = :eid and (:includeHidden = true or c.hidden = false) order by c.createdAt asc")
        List<HmComment> findForEntry(@Param("eid") Long eid, @Param("includeHidden") boolean includeHidden);
    }

    public interface Votes extends JpaRepository<HmVote, HmVote.Key> {
        @Query("select v.entryId, sum(v.value), sum(case when v.value > 0 then 1 else 0 end), sum(case when v.value < 0 then 1 else 0 end) "
                + "from HmVote v where v.entryId in :ids group by v.entryId")
        List<Object[]> tally(@Param("ids") Collection<Long> ids);

        @Query("select v from HmVote v where v.userId = :uid and v.entryId in :ids")
        List<HmVote> findMine(@Param("uid") Long uid, @Param("ids") Collection<Long> ids);
    }

    public interface Sources extends JpaRepository<HmSource, Long> {
        List<HmSource> findByEntryIdOrderByCreatedAtAsc(Long entryId);
        long countByEntryId(Long entryId);
    }
}
