package com.jobportal.controllers;

import com.jobportal.ai.entity.ResumeExtractionResult;
import com.jobportal.ai.repository.ResumeExtractionResultRepository;
import com.jobportal.ai.service.AiTaskService;
import com.jobportal.entity.JobSeekerProfile;
import com.jobportal.entity.Users;
import com.jobportal.repository.JobSeekerProfileRepository;
import com.jobportal.repository.UsersRepository;
import com.jobportal.util.FileUploadUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.util.Optional;

@Controller
@org.springframework.web.bind.annotation.RequestMapping("/job-seeker-profile")
public class JobSeekerProfileController {

    private final UsersRepository usersRepository;
    private final JobSeekerProfileRepository jobSeekerProfileRepository;
    private final AiTaskService aiTaskService;
    private final ResumeExtractionResultRepository resumeExtractionResultRepository;

    public JobSeekerProfileController(
            UsersRepository usersRepository,
            JobSeekerProfileRepository jobSeekerProfileRepository,
            AiTaskService aiTaskService,
            ResumeExtractionResultRepository resumeExtractionResultRepository
    ) {
        this.usersRepository = usersRepository;
        this.jobSeekerProfileRepository = jobSeekerProfileRepository;
        this.aiTaskService = aiTaskService;
        this.resumeExtractionResultRepository = resumeExtractionResultRepository;
    }

    @GetMapping("/")
    public String myProfile(Model model) {
        Users current = requireCurrentUser();
        JobSeekerProfile profile = jobSeekerProfileRepository.findById(current.getUserId())
                .orElseThrow(() -> new IllegalStateException("JobSeekerProfile missing for userId=" + current.getUserId()));
        // Ensure skills are initialized for Thymeleaf rendering.
        if (profile.getSkills() != null) profile.getSkills().size();

        Optional<ResumeExtractionResult> latest = resumeExtractionResultRepository
                .findFirstByUserAccountIdAndVersionOrderByCreatedAtDesc(current.getUserId(), "v1");

        model.addAttribute("profile", profile);
        latest.ifPresent(r -> model.addAttribute("latestExtraction", r));
        return "job-seeker-profile";
    }

    @GetMapping("/{id}")
    public String viewCandidate(@PathVariable("id") Integer id, Model model) {
        JobSeekerProfile profile = jobSeekerProfileRepository.findById(id)
                .orElseThrow(() -> new IllegalStateException("Candidate profile not found id=" + id));
        if (profile.getSkills() != null) profile.getSkills().size();
        Optional<ResumeExtractionResult> latest = resumeExtractionResultRepository
                .findFirstByUserAccountIdAndVersionOrderByCreatedAtDesc(id, "v1");

        model.addAttribute("profile", profile);
        latest.ifPresent(r -> model.addAttribute("latestExtraction", r));
        return "job-seeker-profile";
    }

    @PostMapping("/upload")
    public String uploadResume(
            @RequestParam("resume") MultipartFile resume,
            RedirectAttributes redirectAttributes
    ) throws IOException {
        Users current = requireCurrentUser();
        Integer userId = current.getUserId();

        if (resume == null || resume.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please upload a resume PDF.");
            return "redirect:/job-seeker-profile/";
        }
        String filename = resume.getOriginalFilename() == null ? "" : resume.getOriginalFilename();
        boolean isPdf = filename.toLowerCase().endsWith(".pdf") || "application/pdf".equalsIgnoreCase(resume.getContentType());
        if (!isPdf) {
            redirectAttributes.addFlashAttribute("errorMessage", "Resume must be a PDF file.");
            return "redirect:/job-seeker-profile/";
        }
        // MVP size limit: adjust as needed.
        long maxBytes = 8L * 1024L * 1024L;
        if (resume.getSize() > maxBytes) {
            redirectAttributes.addFlashAttribute("errorMessage", "Resume is too large (max 8MB).");
            return "redirect:/job-seeker-profile/";
        }

        // Single file per user: overwrite resume.pdf.
        String uploadDir = "photos/jobseeker/" + userId;
        String storedFilename = "resume.pdf";
        FileUploadUtil.saveFile(uploadDir, storedFilename, resume);

        JobSeekerProfile profile = jobSeekerProfileRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("JobSeekerProfile missing for userId=" + userId));
        profile.setResume(storedFilename);
        jobSeekerProfileRepository.save(profile);

        // Enqueue AI extraction in background.
        String resumeRelativePath = "jobseeker/" + userId + "/" + storedFilename;
        aiTaskService.enqueueResumeToSkillsV1(userId, resumeRelativePath);

        redirectAttributes.addFlashAttribute("successMessage", "Resume uploaded. AI extraction scheduled.");
        return "redirect:/job-seeker-profile/";
    }

    private Users requireCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
            throw new IllegalStateException("You must be logged in.");
        }
        String email = authentication.getName();
        return usersRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Could not find current user by email=" + email));
    }
}

