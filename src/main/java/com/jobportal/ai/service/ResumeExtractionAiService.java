package com.jobportal.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobportal.ai.client.OpenAiResponsesClient;
import com.jobportal.ai.dto.ResumeToSkillsExtractionDto;
import org.springframework.stereotype.Service;

import java.io.IOException;

@Service
public class ResumeExtractionAiService {

    private final OpenAiResponsesClient openAiResponsesClient;
    private final ObjectMapper objectMapper;

    public ResumeExtractionAiService(OpenAiResponsesClient openAiResponsesClient, ObjectMapper objectMapper) {
        this.openAiResponsesClient = openAiResponsesClient;
        this.objectMapper = objectMapper;
    }

    public ExtractResult extractFromResumeText(String resumeText) throws IOException, InterruptedException {
        if (resumeText == null || resumeText.isBlank()) {
            throw new IllegalArgumentException("resumeText is empty");
        }

        String schemaPrompt = """
You must return ONLY a valid JSON object that matches this schema:
{
  "skills": [
    {
      "name": "string",
      "level": "beginner|intermediate|advanced|expert|unknown",
      "years": "string",
      "evidence": "string"
    }
  ],
  "workAuthorization": {
    "hasSponsorship": true,
    "visaType": "H1B|OPT|None|Unknown",
    "evidence": "string"
  }
}

Rules:
- Output JSON only. No markdown fences. No surrounding commentary.
- If a field is not found, use null or "Unknown" (for strings) where appropriate.
""";

        String prompt = """
You are an expert resume information extraction engine for job matching.

Extract the candidate's skills and work authorization signals from the resume text.

""" + schemaPrompt + "\nResume text:\n" + resumeText;

        String jsonText = openAiResponsesClient.generateJsonFromPrompt(prompt);
        ResumeToSkillsExtractionDto dto = parseAndValidate(jsonText);
        return new ExtractResult(dto, jsonText);
    }

    private ResumeToSkillsExtractionDto parseAndValidate(String jsonText) throws IOException {
        String cleaned = stripCodeFences(jsonText);
        try {
            return objectMapper.readValue(cleaned, ResumeToSkillsExtractionDto.class);
        } catch (IOException first) {
            // If the model returned surrounding text, try to recover the JSON object substring.
            String recovered = recoverJsonObject(cleaned);
            if (recovered == null) throw first;
            return objectMapper.readValue(recovered, ResumeToSkillsExtractionDto.class);
        }
    }

    private String stripCodeFences(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.startsWith("```")) {
            t = t.replaceFirst("^```[a-zA-Z]*\\s*", "");
        }
        if (t.endsWith("```")) {
            t = t.substring(0, t.length() - 3).trim();
        }
        return t;
    }

    private String recoverJsonObject(String s) {
        if (s == null) return null;
        int start = s.indexOf('{');
        int end = s.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return s.substring(start, end + 1);
        }
        return null;
    }

    public record ExtractResult(ResumeToSkillsExtractionDto dto, String rawJsonText) {}
}

