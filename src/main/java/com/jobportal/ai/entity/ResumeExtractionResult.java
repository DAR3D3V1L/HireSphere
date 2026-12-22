package com.jobportal.ai.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "resume_extraction_results")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResumeExtractionResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Integer userAccountId;

    @Column(nullable = false)
    private String version; // e.g. "v1"

    @Lob
    @Column(columnDefinition = "TEXT", nullable = false)
    private String extractedJson;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}

