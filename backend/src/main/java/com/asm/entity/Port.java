package com.asm.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "ports")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Port {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scan_id", nullable = false)
    private Scan scan;

    @Column(nullable = false)
    private Integer port;

    @Column(nullable = false, length = 10)
    private String protocol;

    @Column(length = 100)
    private String service;

    @Column(columnDefinition = "TEXT")
    private String banner;

    @Column(length = 20)
    private String state;
}
