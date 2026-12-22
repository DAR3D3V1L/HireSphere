package com.jobportal.ai.repository;

import com.jobportal.ai.entity.ResumeExtractionResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ResumeExtractionResultRepository extends JpaRepository<ResumeExtractionResult, Long> {
    Optional<ResumeExtractionResult> findFirstByUserAccountIdAndVersionOrderByCreatedAtDesc(Integer userAccountId, String version);
}

