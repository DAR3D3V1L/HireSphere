package com.jobportal.controllers;

import com.jobportal.entity.Users;
import com.jobportal.entity.UsersType;
import com.jobportal.services.UsersService;
import com.jobportal.services.UsersTypeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.validation.BindingResult;

import java.util.List;

@Controller
public class UsersController {

    private final UsersTypeService usersTypeService;
    private  final UsersService usersService;

    @Autowired
    public UsersController(UsersTypeService usersTypeService, UsersService usersService) {
        this.usersTypeService = usersTypeService;
        this.usersService = usersService;
    }

    @GetMapping("/register")
    public String register(Model model) {
        List<UsersType> usersTypes = usersTypeService.getAll();
        model.addAttribute("getAllTypes", usersTypes);

        return "register";
    }

    public record Registration(@NotBlank @Email @Size(max = 255) String email,
                               @NotBlank @Size(min = 8) String password,
                               @NotNull Integer userTypeId) {}

    @PostMapping("/register/new")
    public String userRegistration(@Valid Registration form, BindingResult result, Model model) {
        UsersType type = usersTypeService.getAll().stream()
                .filter(role -> form.userTypeId() != null && role.getUserTypeId() == form.userTypeId())
                .filter(role -> List.of("Recruiter", "Job Seeker").contains(role.getUserTypeName()))
                .findFirst().orElse(null);
        model.addAttribute("email", form.email());
        model.addAttribute("selectedType", form.userTypeId());
        if (result.hasErrors() || type == null) {
            model.addAttribute("error", "Enter a valid email, a password of at least 8 characters and an account type.");
            return register(model);
        }
        String duplicate = "This email is already registered. Log in to continue.";
        if (usersService.emailExists(form.email())) {
            model.addAttribute("error", duplicate);
            return register(model);
        }
        Users user = new Users();
        user.setEmail(form.email());
        user.setPassword(form.password());
        user.setUserTypeId(type);
        try {
            usersService.addNew(user);
        } catch (DataIntegrityViolationException ex) {
            if (!usersService.emailExists(form.email())) throw ex;
            model.addAttribute("error", duplicate);
            return register(model);
        }
        return "redirect:/login?registered";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/logout")
    public String logout(HttpServletRequest request, HttpServletResponse response) {

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication != null) {
            new SecurityContextLogoutHandler().logout(request, response, authentication);
        }

        return "redirect:/";
    }
}
