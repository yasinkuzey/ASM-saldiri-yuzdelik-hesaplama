package com.asm.service;

import com.asm.dto.Dtos;
import com.asm.entity.Domain;
import com.asm.repository.DomainRepository;
import com.asm.security.SsrfGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DomainService {

    private final DomainRepository domainRepository;
    private final SsrfGuard ssrfGuard;
    private final AuditService auditService;

    @Transactional("transactionManager")
    public Dtos.DomainResponse addDomain(Dtos.AddDomainRequest request) {
        String hostname = request.getHostname();
        // Strip protocol and trailing slashes
        hostname = hostname.replaceAll("(?i)^https?://", "")
                           .replaceAll("/+$", "")
                           .toLowerCase().trim();

        // SSRF check
        ssrfGuard.validate(hostname);

        if (domainRepository.existsByHostname(hostname)) {
            throw new IllegalArgumentException("Domain already exists: " + hostname);
        }

        Domain.Classification classification = request.getClassification() != null 
            ? Domain.Classification.valueOf(request.getClassification()) 
            : Domain.Classification.EXTERNAL;

        Domain domain = domainRepository.save(
            Domain.builder()
                .hostname(hostname)
                .classification(classification)
                .build()
        );

        auditService.log("DOMAIN_ADDED", java.util.Map.of("hostname", hostname, "classification", classification.name()));
        return toResponse(domain);
    }

    @Transactional(value = "transactionManager", readOnly = true)
    public List<Dtos.DomainResponse> listDomains() {
        return domainRepository.findAll().stream()
            .map(this::toResponse)
            .collect(Collectors.toList());
    }

    @Transactional(value = "transactionManager", readOnly = true)
    public Domain getDomain(Long id) {
        return domainRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Domain not found: " + id));
    }

    private Dtos.DomainResponse toResponse(Domain d) {
        return Dtos.DomainResponse.builder()
            .id(d.getId())
            .hostname(d.getHostname())
            .classification(d.getClassification().name())
            .createdAt(d.getCreatedAt())
            .build();
    }
}
