package com.vibesphere.api.safety;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
public interface BlockRepository extends JpaRepository<Block,Block.Key>{
 Optional<Block> findByBlockerIdAndBlockedId(Long a,Long b);
 @Query("select b.blockedId from Block b where b.blockerId = :id") List<Long> findBlockedIdsByBlocker(@Param("id") Long id);
 @Query("select b.blockerId from Block b where b.blockedId = :id") List<Long> findBlockerIdsByBlocked(@Param("id") Long id);
 @Query("select count(b) > 0 from Block b where (b.blockerId = :a and b.blockedId = :b) or (b.blockerId = :b and b.blockedId = :a)") boolean existsBetween(@Param("a") Long a,@Param("b") Long b);
}
