package com.asm.repository;

import com.asm.entity.Finding;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface FindingRepository extends JpaRepository<Finding, Long> {
    List<Finding> findByScanIdOrderBySeverityAsc(Long scanId);
    List<Finding> findByScanId(Long scanId);
}
