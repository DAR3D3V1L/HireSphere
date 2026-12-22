package com.jobportal.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "job_seeker_apply", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "job"}))
public class JobApplication {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne
    @JoinColumn(name = "job")
    private JobPostActivity job;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private JobSeekerProfile applicant;

    private LocalDateTime applyDate;
    private String coverLetter;
}
