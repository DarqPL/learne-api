package com.learne.backend.monetization;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.monetization.service.PlanCatalogSeeder;
import com.learne.backend.testsupport.TestDatabaseCleaner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@ActiveProfiles("test")
@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "app.monetization.plans.vip-price-vnd=234000",
        "app.monetization.plans.pro-price-vnd=534000",
        "app.monetization.plans.pro-plus-price-vnd=384000"
})
class StudentPlanCatalogApiTests {
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private CacheManager cacheManager;
    @Autowired private PlanCatalogSeeder planCatalogSeeder;
    @Autowired private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        TestDatabaseCleaner.clean(jdbcTemplate, cacheManager);
        planCatalogSeeder.seed();
    }

    @Test
    void studentCanListCurrentPlanPrices() throws Exception {
        User student = saveUser("student@example.com", UserRole.STUDENT);

        mockMvc.perform(get("/api/student/plans")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + loginAndGetAccessToken(student.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].planCode").value("VIP"))
                .andExpect(jsonPath("$[0].name").value("VIP Plan"))
                .andExpect(jsonPath("$[0].priceVnd").value(234000))
                .andExpect(jsonPath("$[0].updatedAt").doesNotExist())
                .andExpect(jsonPath("$[0].updatedByName").doesNotExist())
                .andExpect(jsonPath("$[1].planCode").value("PRO"))
                .andExpect(jsonPath("$[1].name").value("PRO Plan"))
                .andExpect(jsonPath("$[1].priceVnd").value(534000))
                .andExpect(jsonPath("$[2].planCode").value("PRO_PLUS"))
                .andExpect(jsonPath("$[2].name").value("PRO_PLUS Plan"))
                .andExpect(jsonPath("$[2].priceVnd").value(384000));
    }

    @Test
    void studentEndpointReflectsAdminPriceUpdateAfterCacheEviction() throws Exception {
        User student = saveUser("student@example.com", UserRole.STUDENT);
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        String studentToken = loginAndGetAccessToken(student.getEmail());
        String adminToken = loginAndGetAccessToken(admin.getEmail());

        mockMvc.perform(get("/api/student/plans")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].planCode").value("VIP"))
                .andExpect(jsonPath("$[0].priceVnd").value(234000));

        mockMvc.perform(put("/api/admin/plans/VIP")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "priceVnd": 250000,
                                  "reason": "Quarterly price review"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priceVnd").value(250000));

        mockMvc.perform(get("/api/student/plans")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].planCode").value("VIP"))
                .andExpect(jsonPath("$[0].priceVnd").value(250000));
    }

    @Test
    void unauthenticatedAccessIsRejected() throws Exception {
        mockMvc.perform(get("/api/student/plans"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonStudentAccessIsRejected() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);

        mockMvc.perform(get("/api/student/plans")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + loginAndGetAccessToken(admin.getEmail())))
                .andExpect(status().isForbidden());
    }

    private User saveUser(String email, UserRole role) {
        User user = new User();
        user.setEmail(email);
        user.setFullName(role.name() + " User");
        user.setPasswordHash(passwordEncoder.encode("Password123!"));
        user.setRole(role);
        user.setActive(true);
        return userRepository.save(user);
    }

    private String loginAndGetAccessToken(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "Password123!"
                                }
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.get("accessToken").asText();
    }
}
