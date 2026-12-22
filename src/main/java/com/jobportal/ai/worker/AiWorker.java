package com.jobportal.ai.worker;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobportal.ai.entity.AiTaskQueue;
import com.jobportal.ai.entity.ResumeExtractionResult;
import com.jobportal.ai.pdf.PdfTextExtractor;
import com.jobportal.ai.repository.AiTaskQueueRepository;
import com.jobportal.ai.repository.ResumeExtractionResultRepository;
import com.jobportal.ai.dto.ResumeToSkillsExtractionDto;
import com.jobportal.ai.service.ResumeExtractionAiService;
import com.jobportal.ai.service.ResumeExtractionAiService.ExtractResult;
import com.jobportal.entity.JobSeekerProfile;
import com.jobportal.entity.Skills;
import com.jobportal.repository.JobSeekerProfileRepository;
import com.jobportal.repository.SkillsRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
@EnableScheduling
public class AiWorker {

    private static final String TASK_RESUME_TO_SKILLS_V1 = "RESUME_TO_SKILLS_V1";
    private static final String SUBJECT_TYPE_JOB_SEEKER_PROFILE = "JOB_SEEKER_PROFILE";
    private static final String VERSION_V1 = "v1";

    private final AiTaskQueueRepository aiTaskQueueRepository;
    private final ResumeExtractionResultRepository resumeExtractionResultRepository;
    private final JobSeekerProfileRepository jobSeekerProfileRepository;
    private final SkillsRepository skillsRepository;
    private final ObjectMapper objectMapper;
    private final PdfTextExtractor pdfTextExtractor;
    private final ResumeExtractionAiService resumeExtractionAiService;

    public AiWorker(
            AiTaskQueueRepository aiTaskQueueRepository,
            ResumeExtractionResultRepository resumeExtractionResultRepository,
            JobSeekerProfileRepository jobSeekerProfileRepository,
            SkillsRepository skillsRepository,
            ObjectMapper objectMapper,
            PdfTextExtractor pdfTextExtractor,
            ResumeExtractionAiService resumeExtractionAiService
    ) {
        this.aiTaskQueueRepository = aiTaskQueueRepository;
        this.resumeExtractionResultRepository = resumeExtractionResultRepository;
        this.jobSeekerProfileRepository = jobSeekerProfileRepository;
        this.skillsRepository = skillsRepository;
        this.objectMapper = objectMapper;
        this.pdfTextExtractor = pdfTextExtractor;
        this.resumeExtractionAiService = resumeExtractionAiService;
    }

    @Scheduled(fixedDelayString = "${ai.worker.fixedDelayMs:3000}")
    public void tick() {
        AiTaskQueue task = claimNextTask();
        if (task == null) return;
        processTask(task);
    }

    @Transactional
    protected AiTaskQueue claimNextTask() {
        Optional<AiTaskQueue> claimed = aiTaskQueueRepository.claimNextPendingForUpdate();
        if (claimed.isEmpty()) return null;

        AiTaskQueue task = claimed.get();
        task.setStatus(AiTaskQueue.STATUS_IN_PROGRESS);
        task.setAttempts(task.getAttempts() + 1);
        task.setStartedAt(Instant.now());
        return aiTaskQueueRepository.save(task);
    }

    protected void processTask(AiTaskQueue task) {
        try {
            if (!TASK_RESUME_TO_SKILLS_V1.equals(task.getTaskType())) {
                throw new IllegalArgumentException("Unsupported taskType=" + task.getTaskType());
            }
            if (!SUBJECT_TYPE_JOB_SEEKER_PROFILE.equals(task.getSubjectType())) {
                throw new IllegalArgumentException("Unsupported subjectType=" + task.getSubjectType());
            }

            JsonNode payload = objectMapper.readTree(task.getPayloadJson() == null ? "{}" : task.getPayloadJson());
            String resumeRelativePath = payload.path("resumeRelativePath").asText(null);
            if (resumeRelativePath == null) {
                throw new IllegalArgumentException("payload.resumeRelativePath is required");
            }

            Path photosDir = Paths.get("photos");
            File pdfFile = photosDir.resolve(resumeRelativePath).toFile();
            if (!pdfFile.exists()) {
                throw new IllegalArgumentException("Resume file not found: " + pdfFile.getAbsolutePath());
            }

            String resumeText = pdfTextExtractor.extractText(pdfFile);
            ExtractResult result = resumeExtractionAiService.extractFromResumeText(resumeText);

            // Persist raw extraction result (for review/debug).
            ResumeExtractionResult extractionResult = new ResumeExtractionResult();
            extractionResult.setUserAccountId(task.getSubjectId());
            extractionResult.setVersion(VERSION_V1);
            extractionResult.setExtractedJson(result.rawJsonText());
            extractionResult.setCreatedAt(Instant.now());
            resumeExtractionResultRepository.save(extractionResult);

            // Merge extracted skills/work authorization into existing job seeker profile.
            mergeIntoProfile(task.getSubjectId(), result.dto());

            // Mark task completed.
            markCompleted(task.getId(), result.rawJsonText());
        } catch (Exception e) {
            handleFailure(task, e);
        }
    }

    @Transactional
    protected void markCompleted(Long taskId, String rawResultJson) {
        AiTaskQueue task = aiTaskQueueRepository.findById(taskId).orElseThrow(EntityNotFoundException::new);
        task.setStatus(AiTaskQueue.STATUS_COMPLETED);
        task.setResultJson(rawResultJson);
        task.setError(null);
        task.setFinishedAt(Instant.now());
        aiTaskQueueRepository.save(task);
    }

    @Transactional
    protected void handleFailure(AiTaskQueue task, Exception e) {
        AiTaskQueue current = aiTaskQueueRepository.findById(task.getId()).orElseThrow(EntityNotFoundException::new);
        String msg = e.getMessage() == null ? e.toString() : e.getMessage();

        current.setError(msg);
        current.setFinishedAt(Instant.now());

        int attempts = current.getAttempts() == null ? 1 : current.getAttempts();
        Integer maxAttempts = current.getMaxAttempts() == null ? 3 : current.getMaxAttempts();

        if (attempts >= maxAttempts) {
            current.setStatus(AiTaskQueue.STATUS_FAILED);
        } else {
            current.setStatus(AiTaskQueue.STATUS_PENDING);
            current.setResultJson(null);
        }
        aiTaskQueueRepository.save(current);
    }

    @Transactional
    protected void mergeIntoProfile(Integer userAccountId, ResumeToSkillsExtractionDto dto) {
        JobSeekerProfile profile = jobSeekerProfileRepository.findById(userAccountId)
                .orElseThrow(() -> new EntityNotFoundException("JobSeekerProfile not found for userAccountId=" + userAccountId));

        // Load current skills and merge by normalized name.
        List<Skills> existing = skillsRepository.findByJobSeekerProfile(profile);
        Map<String, Skills> bySkillLower = new HashMap<>();
        for (Skills s : existing) {
            if (s.getName() != null) bySkillLower.put(normalizeSkillName(s.getName()), s);
        }

        if (dto.getSkills() != null) {
            for (var extracted : dto.getSkills()) {
                if (extracted.getName() == null || extracted.getName().isBlank()) continue;

                String key = normalizeSkillName(extracted.getName());
                Skills skill = bySkillLower.get(key);
                if (skill == null) {
                    skill = new Skills();
                    skill.setName(extracted.getName());
                    skill.setJobSeekerProfile(profile);
                }
                skill.setExperienceLevel(extracted.getLevel());
                skill.setYearsOfExperience(extracted.getYears());
                skillsRepository.save(skill);
                bySkillLower.put(key, skill);
            }
        }

        // Work authorization: store visaType only into the existing misspelled field.
        if (dto.getWorkAuthorization() != null && dto.getWorkAuthorization().getVisaType() != null) {
            profile.setWorkAuthorazation(dto.getWorkAuthorization().getVisaType());
        }
        jobSeekerProfileRepository.save(profile);
    }

    private String normalizeSkillName(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }
}

