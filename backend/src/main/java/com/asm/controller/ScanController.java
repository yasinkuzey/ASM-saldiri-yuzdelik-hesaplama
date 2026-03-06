package com.asm.controller;

import com.asm.dto.Dtos;
import com.asm.entity.Finding;
import com.asm.entity.Port;
import com.asm.entity.Scan;
import com.asm.repository.FindingRepository;
import com.asm.repository.PortRepository;
import com.asm.repository.ScanRepository;
import com.asm.service.PdfReportService;
import com.asm.service.ScanService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ScanController {

    private final ScanService scanService;
    private final PdfReportService pdfReportService;
    private final ScanRepository scanRepository;
    private final FindingRepository findingRepository;
    private final PortRepository portRepository;
    private final com.asm.service.RedisQueueService redisQueueService;

    @PostMapping("/api/domains/{domainId}/scans")
    public ResponseEntity<Dtos.ScanResponse> startScan(@PathVariable Long domainId) {
        Dtos.ScanResponse response = scanService.createScanRecord(domainId);
        redisQueueService.enqueueScan(response.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/api/domains/{domainId}/scans")
    public ResponseEntity<List<Dtos.ScanResponse>> listScans(@PathVariable Long domainId) {
        return ResponseEntity.ok(scanService.listScans(domainId));
    }

    @GetMapping("/api/scans/{scanId}")
    public ResponseEntity<Dtos.ScanResponse> getScan(@PathVariable Long scanId) {
        return ResponseEntity.ok(scanService.getScan(scanId));
    }

    @GetMapping("/api/scans/{scanId}/report.pdf")
    public ResponseEntity<byte[]> downloadReport(@PathVariable Long scanId) {
        Scan scan = scanRepository.findById(scanId)
            .orElseThrow(() -> new IllegalArgumentException("Scan not found: " + scanId));
        List<Finding> findings = findingRepository.findByScanId(scanId);
        List<Port> ports = portRepository.findByScanId(scanId);

        byte[] pdf = pdfReportService.generateReport(scan, findings, ports);

        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=scan-report-" + scanId + ".pdf")
            .contentType(MediaType.APPLICATION_PDF)
            .body(pdf);
    }
}
