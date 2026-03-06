package com.asm.service;

import com.asm.entity.Domain;
import com.asm.entity.Finding;
import com.asm.entity.Port;
import com.asm.entity.graph.AssetNode;
import com.asm.entity.graph.ServiceNode;
import com.asm.entity.graph.VulnerabilityNode;
import com.asm.repository.graph.AssetNodeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.asm.entity.Scan;
import java.util.Collections;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GraphSyncService {

    private final AssetNodeRepository assetNodeRepository;

    @Transactional("neo4jTransactionManager")
    public void syncScan(Scan scan) {
        Domain domain = scan.getDomain();
        AssetNode node = new AssetNode();
        node.setId(domain.getHostname());
        node.setType("DOMAIN");
        node.setClassification(domain.getClassification().name());

        // Sync Ports to ServiceNodes
        if (scan.getPorts() != null) {
            node.setExposedServices(scan.getPorts().stream()
                .map(p -> mapPortToService(p, scan))
                .collect(Collectors.toSet()));
        }

        assetNodeRepository.save(node);
    }

    private ServiceNode mapPortToService(Port port, Scan scan) {
        ServiceNode service = new ServiceNode();
        service.setId(scan.getDomain().getHostname() + ":" + port.getPort());
        service.setPort(port.getPort());
        service.setBanner(port.getService());

        // Extract potential vulnerabilities from findings in the same scan
        if (scan.getFindings() != null) {
            service.setVulnerabilities(scan.getFindings().stream()
                .filter(f -> f.getFindingType().startsWith("CVE"))
                .map(this::mapFindingToVulnerability)
                .collect(Collectors.toSet()));
        }
        return service;
    }

    private VulnerabilityNode mapFindingToVulnerability(Finding finding) {
        VulnerabilityNode vuln = new VulnerabilityNode();
        vuln.setId(finding.getFindingType()); // Assuming CVE-ID is stored here
        vuln.setCvss(getSeverityScore(finding.getSeverity()));
        vuln.setExploitAvailable(true); // Placeholder logic
        return vuln;
    }

    private double getSeverityScore(Finding.Severity severity) {
        return switch (severity) {
            case CRITICAL -> 9.5;
            case HIGH -> 7.5;
            case MEDIUM -> 5.0;
            case LOW -> 2.5;
        };
    }
}
