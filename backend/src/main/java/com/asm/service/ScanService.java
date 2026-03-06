package com.asm.service;

import com.asm.dto.Dtos;
import com.asm.entity.*;
import com.asm.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ScanService {

    private final ScanRepository scanRepository;
    private final DomainRepository domainRepository;
    private final FindingRepository findingRepository;
    private final PortRepository portRepository;
    private final RedisQueueService redisQueueService;
    private final ScoreCalculator scoreCalculator;
    private final DiffEngine diffEngine;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final GraphSyncService graphSyncService;

    @Transactional("transactionManager")
    public Dtos.ScanResponse createScanRecord(Long domainId) {
        Domain domain = domainRepository.findById(domainId)
            .orElseThrow(() -> new IllegalArgumentException("Domain not found: " + domainId));

        Scan scan = Scan.builder()
            .domain(domain)
            .status(Scan.ScanStatus.QUEUED)
            .build();
        scan = scanRepository.save(scan);

        auditService.log("SCAN_QUEUED", java.util.Map.of("scanId", scan.getId(), "domain", domain.getHostname()));

        return toResponse(scan, Collections.emptyList(), null);
    }

    @Transactional(value = "transactionManager", readOnly = true)
    public List<Dtos.ScanResponse> listScans(Long domainId) {
        return scanRepository.findByDomainIdOrderByCreatedAtDesc(domainId).stream()
            .map(s -> toResponse(s, Collections.emptyList(), null))
            .collect(Collectors.toList());
    }

    @Transactional(value = "transactionManager", readOnly = true)
    public Dtos.ScanResponse getScan(Long scanId) {
        Scan scan = scanRepository.findById(scanId)
            .orElseThrow(() -> new IllegalArgumentException("Scan not found: " + scanId));
        List<Finding> findings = findingRepository.findByScanId(scanId);

        // Get previous scan for diff
        List<Scan> previousScans = scanRepository.findDoneByDomainIdOrderByFinishedAtDesc(scan.getDomain().getId());
        Dtos.DiffSummary diff = null;
        if (scan.getStatus() == Scan.ScanStatus.DONE) {
            List<Finding> previousFindings = previousScans.stream()
                .filter(ps -> !ps.getId().equals(scanId))
                .findFirst()
                .map(ps -> findingRepository.findByScanId(ps.getId()))
                .orElse(Collections.emptyList());
            diff = diffEngine.compute(previousFindings, findings);
        }

        return toResponse(scan, findings, diff);
    }

    // Called by internal API
    @Transactional("transactionManager")
    public void updateStatus(Long scanId, String status, String error) {
        Scan scan = scanRepository.findById(scanId)
            .orElseThrow(() -> new IllegalArgumentException("Scan not found: " + scanId));

        Scan.ScanStatus newStatus = Scan.ScanStatus.valueOf(status);
        scan.setStatus(newStatus);
        scan.setError(error);

        if (newStatus == Scan.ScanStatus.RUNNING && scan.getStartedAt() == null) {
            scan.setStartedAt(OffsetDateTime.now());
        }
        if (newStatus == Scan.ScanStatus.DONE || newStatus == Scan.ScanStatus.FAILED) {
            scan.setFinishedAt(OffsetDateTime.now());
            
            if (newStatus == Scan.ScanStatus.DONE) {
                List<Finding> findings = findingRepository.findByScanId(scanId);
                scan.setScore(scoreCalculator.calculate(scan.getDomain().getClassification(), findings));
                
                // Trigger Graph Sync
                graphSyncService.syncScan(scan);
            }
        }

        scanRepository.save(scan);
        auditService.log("SCAN_STATUS_UPDATED", java.util.Map.of("scanId", scanId, "status", status));
    }

    // Called by internal API
    @Transactional("transactionManager")
    public void addFindings(Long scanId, List<Dtos.AddFindingRequest> requests) {
        Scan scan = scanRepository.findById(scanId)
            .orElseThrow(() -> new IllegalArgumentException("Scan not found: " + scanId));

        List<Finding> findings = requests.stream().map(r -> Finding.builder()
            .scan(scan)
            .severity(Finding.Severity.valueOf(r.getSeverity()))
            .findingType(r.getFindingType())
            .title(r.getTitle())
            .evidence(r.getEvidence())
            .recommendation(r.getRecommendation())
            .build()
        ).collect(Collectors.toList());

        findingRepository.saveAll(findings);

        // Send notifications for high/critical
        notificationService.notifyOnHighSeverity(scan, findings);
    }

    // Called by internal API
    @Transactional("transactionManager")
    public void addPorts(Long scanId, List<Dtos.AddPortRequest> requests) {
        Scan scan = scanRepository.findById(scanId)
            .orElseThrow(() -> new IllegalArgumentException("Scan not found: " + scanId));

        List<Port> ports = requests.stream().map(r -> Port.builder()
            .scan(scan)
            .port(r.getPort())
            .protocol(r.getProtocol())
            .service(r.getService())
            .banner(r.getBanner())
            .state(r.getState())
            .build()
        ).collect(Collectors.toList());

        portRepository.saveAll(ports);
    }

    private Dtos.ScanResponse toResponse(Scan scan, List<Finding> findings, Dtos.DiffSummary diff) {
        Integer score = scan.getScore();
        if (score == null && scan.getStatus() == Scan.ScanStatus.DONE) {
            score = scoreCalculator.calculate(scan.getDomain().getClassification(), findings);
        }

        // Get previous score for trend
        Integer previousScore = scanRepository.findDoneByDomainIdOrderByFinishedAtDesc(scan.getDomain().getId()).stream()
            .filter(ps -> !ps.getId().equals(scan.getId()))
            .findFirst()
            .map(ps -> ps.getScore())
            .orElse(null);

        return Dtos.ScanResponse.builder()
            .id(scan.getId())
            .domainId(scan.getDomain().getId())
            .hostname(scan.getDomain().getHostname())
            .status(scan.getStatus())
            .createdAt(scan.getCreatedAt())
            .startedAt(scan.getStartedAt())
            .finishedAt(scan.getFinishedAt())
            .error(scan.getError())
            .score(score)
            .previousScore(previousScore)
            .findings(findings.stream().map(this::toFindingResponse).collect(Collectors.toList()))
            .diff(diff)
            .build();
    }

    private Dtos.FindingResponse toFindingResponse(Finding f) {
        return Dtos.FindingResponse.builder()
            .id(f.getId())
            .severity(f.getSeverity().name())
            .findingType(f.getFindingType())
            .title(f.getTitle())
            .evidence(f.getEvidence())
            .recommendation(f.getRecommendation())
            .createdAt(f.getCreatedAt())
            .build();
    }
}
