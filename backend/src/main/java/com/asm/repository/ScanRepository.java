package com.asm.repository;

import com.asm.entity.Scan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface ScanRepository extends JpaRepository<Scan, Long> {
    List<Scan> findByDomainIdOrderByCreatedAtDesc(Long domainId);

    @Query("SELECT s FROM Scan s WHERE s.domain.id = :domainId AND s.status = 'DONE' ORDER BY s.finishedAt DESC")
    List<Scan> findDoneByDomainIdOrderByFinishedAtDesc(@Param("domainId") Long domainId);

    Optional<Scan> findTopByDomainIdAndStatusOrderByFinishedAtDesc(Long domainId, Scan.ScanStatus status);
}
