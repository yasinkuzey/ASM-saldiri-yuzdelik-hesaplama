package com.asm.service;

import com.asm.entity.AuditLog;
import com.asm.repository.AuditLogRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    @Async
    public void log(String action, Object meta) {
        try {
            String json = meta != null ? objectMapper.writeValueAsString(meta) : null;
            AuditLog entry = AuditLog.builder()
                .action(action)
                .metaJson(json)
                .build();
            auditLogRepository.save(entry);
        } catch (Exception e) {
            log.error("Failed to write audit log for action {}: {}", action, e.getMessage());
        }
    }
}
