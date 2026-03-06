package com.asm.dto;

import com.asm.entity.Finding;
import com.asm.entity.Scan;
import jakarta.validation.constraints.*;
import lombok.*;
import java.time.OffsetDateTime;
import java.util.List;

public class Dtos {

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class AddDomainRequest {
        @NotBlank(message = "hostname is required")
        @Size(max = 253)
        @Pattern(
            regexp = "^(https?://)?([a-zA-Z0-9]([a-zA-Z0-9\\-]{0,61}[a-zA-Z0-9])?(\\.[a-zA-Z0-9]([a-zA-Z0-9\\-]{0,61}[a-zA-Z0-9])?)*)$",
            message = "Invalid hostname format"
        )
        private String hostname;

        @Pattern(regexp = "PRODUCTION|STAGING|EXTERNAL|INTERNAL", message = "Invalid classification")
        private String classification;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class UpdateScanStatusRequest {
        @NotBlank(message = "status is required")
        @Pattern(regexp = "QUEUED|RUNNING|DONE|FAILED", message = "Invalid status value")
        private String status;
        
        @Size(max = 4000)
        private String error;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class AddFindingRequest {
        @NotBlank(message = "severity is required")
        @Pattern(regexp = "LOW|MEDIUM|HIGH|CRITICAL", message = "Invalid severity value")
        private String severity;

        @NotBlank(message = "findingType is required")
        @Size(max = 100)
        private String findingType;

        @NotBlank(message = "title is required")
        @Size(max = 500)
        private String title;

        private String evidence;
        private String recommendation;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class AddPortRequest {
        @NotNull(message = "port is required")
        @Min(1) @Max(65535)
        private Integer port;

        @NotBlank(message = "protocol is required")
        @Size(max = 10)
        private String protocol;

        @Size(max = 100)
        private String service;

        private String banner;
        
        @Size(max = 20)
        private String state;
    }

    // ---- Response DTOs ----

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class DomainResponse {
        private Long id;
        private String hostname;
        private String classification;
        private OffsetDateTime createdAt;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class ScanResponse {
        private Long id;
        private Long domainId;
        private String hostname;
        private Scan.ScanStatus status;
        private OffsetDateTime createdAt;
        private OffsetDateTime startedAt;
        private OffsetDateTime finishedAt;
        private String error;
        private Integer score;
        private Integer previousScore;
        private List<FindingResponse> findings;
        private DiffSummary diff;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class FindingResponse {
        private Long id;
        private String severity;
        private String findingType;
        private String title;
        private String evidence;
        private String recommendation;
        private OffsetDateTime createdAt;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class DiffSummary {
        private List<String> newFindings;      // finding types new in this scan
        private List<String> resolvedFindings; // finding types gone compared to previous
    }
}
