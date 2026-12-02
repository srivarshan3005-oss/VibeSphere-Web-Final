package com.vibesphere.api.safety;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ReportRepository extends JpaRepository<Report,Long>{
 @EntityGraph(attributePaths="reporter") Page<Report> findByStatus(String status,Pageable pageable);
 @EntityGraph(attributePaths="reporter") Page<Report> findAllBy(Pageable pageable);
 boolean existsByReporter_IdAndTargetTypeAndTargetIdAndStatus(Long reporterId,String targetType,Long targetId,String status);
}
