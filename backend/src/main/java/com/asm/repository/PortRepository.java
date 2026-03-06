package com.asm.repository;

import com.asm.entity.Port;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PortRepository extends JpaRepository<Port, Long> {
    List<Port> findByScanId(Long scanId);
}
