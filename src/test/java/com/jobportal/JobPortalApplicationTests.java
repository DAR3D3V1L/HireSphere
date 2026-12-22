package com.jobportal;

import com.jobportal.entity.JobCompany;
import com.jobportal.entity.JobLocation;
import com.jobportal.entity.JobPostActivity;
import com.jobportal.repository.JobPostActivityRepository;
import org.springframework.transaction.annotation.Transactional;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class JobPortalApplicationTests {
    @Autowired MockMvc mvc;

    @Test
    void publicPagesRender() throws Exception {
        for (String path : new String[]{"/", "/register", "/login"}) {
            mvc.perform(get(path)).andExpect(status().isOk())
                    .andExpect(content().string(containsString("HireSphere")));
        }
    }

    @Test
    void unmatchedSearchOffersRecovery() throws Exception {
        mvc.perform(get("/global-search/").param("job", "Architect").param("location", "Paris"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Try a broader search")));
    }

    @Test
    @Transactional
    void searchMatchesCompanyAndLocationTogether(@Autowired JobPostActivityRepository jobs) throws Exception {
        JobPostActivity post = new JobPostActivity();
        post.setJobTitle("Product Designer");
        post.setJobCompanyId(new JobCompany(null, "Studio North", null));
        post.setJobLocationId(new JobLocation(null, "Austin", "Texas", "USA"));
        jobs.saveAndFlush(post);

        mvc.perform(get("/global-search/").param("job", " studio ").param("location", "TEX"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Product Designer")));
        mvc.perform(get("/global-search/").param("job", "Designer").param("location", "Paris"))
                .andExpect(content().string(containsString("0 jobs found")));
    }

    @Test
    void bothRolesCanRegisterAndReachDashboard(@Autowired JdbcTemplate db) throws Exception {
        db.update("insert into users_type(user_type_id, user_type_name) values (1,'Recruiter'),(2,'Job Seeker')");
        for (String role : new String[]{"1", "2"}) {
            String email = "role" + role + "@example.com";
            mvc.perform(post("/register/new").param("email", email)
                    .param("password", "sample-password").param("userTypeId", role))
                    .andExpect(redirectedUrl("/login?registered"));
            mvc.perform(post("/register/new").param("email", email)
                    .param("password", "sample-password").param("userTypeId", role))
                    .andExpect(content().string(containsString("already registered")));
            MockHttpSession session = new MockHttpSession();
            mvc.perform(post("/login").session(session).param("username", email)
                    .param("password", "sample-password"))
                    .andExpect(redirectedUrl("/dashboard/"));
            mvc.perform(get("/dashboard/").session(session))
                    .andExpect(status().isOk()).andExpect(content().string(containsString(email)));
        }
    }
}
