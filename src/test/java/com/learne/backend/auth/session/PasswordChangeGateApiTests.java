package com.learne.backend.auth.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learne.backend.auth.session.security.PasswordChangeRequiredFilter;
import com.learne.backend.auth.session.service.AuthProperties;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.testsupport.TestDatabaseCleaner;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@ActiveProfiles("test")
@AutoConfigureMockMvc
@SpringBootTest
class PasswordChangeGateApiTests {

    private static final String PASSWORD = "Password123";
    private static final String NEW_PASSWORD = "Password456";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuthProperties authProperties;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private SecurityFilterChain securityFilterChain;

    @Autowired
    private FilterRegistrationBean<PasswordChangeRequiredFilter> passwordChangeRequiredFilterRegistration;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        TestDatabaseCleaner.clean(jdbcTemplate);
    }

    @Test
    void studentWithMustChangePasswordIsGatedUntilPasswordIsChanged() throws Exception {
        User student = saveUser("student@example.com", UserRole.STUDENT, true);
        String accessToken = loginAndGetAccessToken("student@example.com", PASSWORD);

        mockMvc.perform(get("/api/student/subscription").header(HttpHeaders.AUTHORIZATION, bearer(accessToken)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"))
                .andExpect(jsonPath("$.message").value("Password change required."));

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true));

        mockMvc.perform(post("/api/auth/change-password")
                        .header(HttpHeaders.AUTHORIZATION, bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "%s",
                                  "newPassword": "%s",
                                  "confirmNewPassword": "%s"
                                }
                                """.formatted(PASSWORD, NEW_PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isOk());

        String newAccessToken = loginAndGetAccessToken("student@example.com", NEW_PASSWORD);
        assertThat(userRepository.findById(student.getId()).orElseThrow().isMustChangePassword()).isFalse();

        mockMvc.perform(get("/api/student/subscription").header(HttpHeaders.AUTHORIZATION, bearer(newAccessToken)))
                .andExpect(status().isOk());
    }

    @Test
    void teacherWithMustChangePasswordIsGated() throws Exception {
        saveUser("teacher@example.com", UserRole.TEACHER, true);
        String accessToken = loginAndGetAccessToken("teacher@example.com", PASSWORD);

        mockMvc.perform(get("/api/teacher/dashboard").header(HttpHeaders.AUTHORIZATION, bearer(accessToken)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"))
                .andExpect(jsonPath("$.message").value("Password change required."));
    }

    @Test
    void adminWithMustChangePasswordIsGated() throws Exception {
        saveUser("admin@example.com", UserRole.ADMIN, true);
        String accessToken = loginAndGetAccessToken("admin@example.com", PASSWORD);

        mockMvc.perform(get("/api/admin/teachers").header(HttpHeaders.AUTHORIZATION, bearer(accessToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
    }

    @Test
    void gatedUserCanLogout() throws Exception {
        saveUser("student@example.com", UserRole.STUDENT, true);
        LoginSession session = login("student@example.com", PASSWORD);

        mockMvc.perform(post("/api/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, bearer(session.accessToken()))
                        .cookie(new Cookie(authProperties.refreshCookieName(), session.refreshToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Logged out successfully."))
                .andExpect(header().exists(HttpHeaders.SET_COOKIE));
    }

    @Test
    void gatedUserCanRefreshWithTheRefreshCookie() throws Exception {
        saveUser("student@example.com", UserRole.STUDENT, true);
        LoginSession session = login("student@example.com", PASSWORD);

        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(new Cookie(authProperties.refreshCookieName(), session.refreshToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(header().exists(HttpHeaders.SET_COOKIE));
    }

    @Test
    void optionsOnAProtectedPathIsNotBlockedByTheGate() throws Exception {
        saveUser("student@example.com", UserRole.STUDENT, true);
        String accessToken = loginAndGetAccessToken("student@example.com", PASSWORD);

        mockMvc.perform(options("/api/student/subscription")
                        .header(HttpHeaders.AUTHORIZATION, bearer(accessToken)))
                .andExpect(status().isOk());
    }

    @Test
    void publicAuthPathWithABearerTokenIsNotBlockedByTheGate() throws Exception {
        saveUser("student@example.com", UserRole.STUDENT, true);
        String accessToken = loginAndGetAccessToken("student@example.com", PASSWORD);

        mockMvc.perform(post("/api/auth/login")
                        .header(HttpHeaders.AUTHORIZATION, bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "student@example.com",
                                  "password": "%s"
                                }
                                """.formatted(PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString());
    }

    @Test
    void studentTokenCannotReachTeacherRoutes() throws Exception {
        saveUser("student@example.com", UserRole.STUDENT, false);
        String accessToken = loginAndGetAccessToken("student@example.com", PASSWORD);

        mockMvc.perform(get("/api/teacher/students").header(HttpHeaders.AUTHORIZATION, bearer(accessToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").doesNotExist());
    }

    @Test
    void adminTokenCannotReachTeacherRoutes() throws Exception {
        saveUser("admin@example.com", UserRole.ADMIN, false);
        String accessToken = loginAndGetAccessToken("admin@example.com", PASSWORD);

        mockMvc.perform(get("/api/teacher/students").header(HttpHeaders.AUTHORIZATION, bearer(accessToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").doesNotExist());
    }

    @Test
    void userWithoutMustChangePasswordIsNotGated() throws Exception {
        saveUser("student@example.com", UserRole.STUDENT, false);
        String accessToken = loginAndGetAccessToken("student@example.com", PASSWORD);

        mockMvc.perform(get("/api/student/subscription").header(HttpHeaders.AUTHORIZATION, bearer(accessToken)))
                .andExpect(status().isOk());
    }

    @Test
    void gateDoesNotTurnAnonymousRequestsIntoPasswordChangeErrors() throws Exception {
        mockMvc.perform(get("/api/student/subscription"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").doesNotExist());
    }

    @Test
    void passwordChangeGateIsRegisteredOnceAfterJwtWithServletRegistrationDisabled() {
        var filters = securityFilterChain.getFilters();
        var names = filters.stream().map(filter -> filter.getClass().getSimpleName()).toList();
        assertThat(names).containsOnlyOnce("PasswordChangeRequiredFilter");
        assertThat(names.indexOf("PasswordChangeRequiredFilter")).isGreaterThan(names.indexOf("JwtAuthenticationFilter"));
        assertThat(passwordChangeRequiredFilterRegistration.isEnabled()).isFalse();
        assertThat(filters).containsOnlyOnce(passwordChangeRequiredFilterRegistration.getFilter());
    }

    private String bearer(String accessToken) {
        return "Bearer " + accessToken;
    }

    private User saveUser(String email, UserRole role, boolean mustChangePassword) {
        User user = new User();
        user.setEmail(email);
        user.setFullName(role.name().charAt(0) + role.name().substring(1).toLowerCase() + " User");
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        user.setRole(role);
        user.setActive(true);
        user.setLocked(false);
        user.setMustChangePassword(mustChangePassword);
        return userRepository.save(user);
    }

    private String loginAndGetAccessToken(String email, String password) throws Exception {
        return login(email, password).accessToken();
    }

    private LoginSession login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "%s"
                                }
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        Cookie refreshCookie = result.getResponse().getCookie(authProperties.refreshCookieName());
        assertThat(refreshCookie).isNotNull();
        return new LoginSession(body.get("accessToken").asText(), refreshCookie.getValue());
    }

    private record LoginSession(String accessToken, String refreshToken) {
    }
}
