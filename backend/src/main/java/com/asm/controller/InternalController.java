package com.asm.controller;

import com.asm.dto.Dtos;
import com.asm.service.ScanService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/internal/scans")
@RequiredArgsConstructor
public class InternalController {

    private final ScanService scanService;

    @PostMapping("/{scanId}/status")
    public ResponseEntity<Map<String, String>> updateStatus(
            @PathVariable Long scanId,
            @Valid @RequestBody Dtos.UpdateScanStatusRequest request) {
        scanService.updateStatus(scanId, request.getStatus(), request.getError());
        return ResponseEntity.ok(Map.of("result", "ok"));
    }

    @PostMapping("/{scanId}/findings")
    public ResponseEntity<Map<String, String>> addFindings(
            @PathVariable Long scanId,
            @Valid @RequestBody List<Dtos.AddFindingRequest> findings) {
        scanService.addFindings(scanId, findings);
        return ResponseEntity.ok(Map.of("result", "ok", "count", String.valueOf(findings.size())));
    }

    @PostMapping("/{scanId}/ports")
    public ResponseEntity<Map<String, String>> addPorts(
            @PathVariable Long scanId,
            @Valid @RequestBody List<Dtos.AddPortRequest> ports) {
        scanService.addPorts(scanId, ports);
        return ResponseEntity.ok(Map.of("result", "ok", "count", String.valueOf(ports.size())));
    }
}
