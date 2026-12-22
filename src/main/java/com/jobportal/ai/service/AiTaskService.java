package com.jobportal.ai.service;

import com.jobportal.ai.entity.AiTaskQueue;
import com.jobportal.ai.repository.AiTaskQueueRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class AiTaskService {

    private static final String TASK_RESUME_TO_SKILLS_V1 = "RESUME_TO_SKILLS_V1";
    private static final String SUBJECT_TYPE_JOB_SEEKER_PROFILE = "JOB_SEEKER_PROFILE";

    private final AiTaskQueueRepository aiTaskQueueRepository;
    private final ObjectMapper objectMapper;

    public AiTaskService(AiTaskQueueRepository aiTaskQueueRepository, ObjectMapper objectMapper) {
        this.aiTaskQueueRepository = aiTaskQueueRepository;
        this.objectMapper = objectMapper;
    }

    public void enqueueResumeToSkillsV1(Integer userAccountId, String resumeRelativePath) {
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("resumeRelativePath", resumeRelativePath);

        AiTaskQueue task = new AiTaskQueue();
        task.setTaskType(TASK_RESUME_TO_SKILLS_V1);
        task.setSubjectType(SUBJECT_TYPE_JOB_SEEKER_PROFILE);
        task.setSubjectId(userAccountId);
        task.setStatus(AiTaskQueue.STATUS_PENDING);
        task.setAttempts(0);
        task.setMaxAttempts(3);
        task.setPayloadJson(payload.toString());
        task.setResultJson(null);
        task.setError(null);
        task.setCreatedAt(Instant.now());

        aiTaskQueueRepository.save(task);
    }
}

