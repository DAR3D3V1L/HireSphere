package com.jobportal.ai.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.Instant;

@Entity
@Table(name = "ai_task_queue")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiTaskQueue {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_FAILED = "FAILED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String taskType;

    @Column(nullable = false)
    private String subjectType;

    @Column(nullable = false)
    private Integer subjectId;

    @Column(nullable = false)
    private String status = STATUS_PENDING;

    @Column(nullable = false)
    private Integer attempts = 0;

    @Column(nullable = false)
    private Integer maxAttempts = 3;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String payloadJson;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String resultJson;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String error;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    private Instant startedAt;
    private Instant finishedAt;
}

