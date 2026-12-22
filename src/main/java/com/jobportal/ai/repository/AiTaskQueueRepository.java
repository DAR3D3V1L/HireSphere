package com.jobportal.ai.repository;

import com.jobportal.ai.entity.AiTaskQueue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AiTaskQueueRepository extends JpaRepository<AiTaskQueue, Long> {

    @Query(
            value = "SELECT * FROM ai_task_queue " +
                    "WHERE status = 'PENDING' AND attempts < max_attempts " +
                    "ORDER BY id ASC " +
                    "LIMIT 1 FOR UPDATE SKIP LOCKED",
            nativeQuery = true
    )
    Optional<AiTaskQueue> claimNextPendingForUpdate();
}

