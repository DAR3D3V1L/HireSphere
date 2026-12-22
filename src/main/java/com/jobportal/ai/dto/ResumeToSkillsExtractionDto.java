package com.jobportal.ai.dto;

import lombok.Data;
import java.util.List;

@Data
public class ResumeToSkillsExtractionDto {
    private List<ExtractedSkill> skills;
    private WorkAuthorization workAuthorization;

    @Data
    public static class ExtractedSkill {
        private String name;
        private String level; // beginner|intermediate|advanced|expert|unknown
        private String years; // string to preserve formatting
        private String evidence; // optional; not persisted in v1
    }

    @Data
    public static class WorkAuthorization {
        private Boolean hasSponsorship;
        private String visaType; // H1B|OPT|None|Unknown
        private String evidence; // optional; not persisted in v1
    }
}

