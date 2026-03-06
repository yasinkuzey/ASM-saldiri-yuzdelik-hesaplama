package com.asm.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.OffsetDateTime;
import java.util.List;

@Entity
@Table(name = "domains")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Domain {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 253)
    private String hostname;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private Classification classification;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @OneToMany(mappedBy = "domain", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<Scan> scans;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
        if (classification == null) classification = Classification.EXTERNAL;
    }

    public enum Classification {
        PRODUCTION, STAGING, EXTERNAL, INTERNAL
    }
}
