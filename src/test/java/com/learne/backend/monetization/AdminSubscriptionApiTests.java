package com.learne.backend.monetization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learne.backend.cache.CacheKeySupport;
import com.learne.backend.cache.CacheNames;
import com.learne.backend.domain.auth.AccountOrigin;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.monetization.entity.Order;
import com.learne.backend.monetization.entity.OrderItem;
import com.learne.backend.monetization.entity.Subscription;
import com.learne.backend.monetization.enums.OrderItemProductType;
import com.learne.backend.monetization.enums.OrderStatus;
import com.learne.backend.monetization.enums.OrderType;
import com.learne.backend.monetization.enums.PaymentProvider;
import com.learne.backend.monetization.enums.PlanCode;
import com.learne.backend.monetization.enums.SubscriptionSource;
import com.learne.backend.monetization.enums.SubscriptionStatus;
import com.learne.backend.monetization.repository.OrderRepository;
import com.learne.backend.monetization.repository.SubscriptionRepository;
import com.learne.backend.monetization.service.PlanCatalogSeeder;
import com.learne.backend.testsupport.TestDatabaseCleaner;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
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
class AdminSubscriptionApiTests {
    @Autowired private UserRepository userRepository;
    @Autowired private SubscriptionRepository subscriptionRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private CacheManager cacheManager;
    @Autowired private PlanCatalogSeeder planCatalogSeeder;
    @Autowired private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private User admin;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        TestDatabaseCleaner.clean(jdbcTemplate, cacheManager);
        planCatalogSeeder.seed();
        admin = saveUser("admin@example.com", UserRole.ADMIN, AccountOrigin.ADMIN_CREATED);
        adminToken = loginAndGetAccessToken(admin.getEmail());
    }

    @Test
    void freeStudentCanBeAssignedWithStableEmptyToken() throws Exception {
        User student = saveUser("free-student@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        Instant beforePreview = Instant.now();

        JsonNode firstPreview = preview(student.getId(), """
                {"planCode": "PRO"}
                """);
        JsonNode secondPreview = preview(student.getId(), """
                {"planCode": "PRO"}
                """);

        String emptyToken = firstPreview.get("timelineToken").asText();
        assertThat(emptyToken).isNotBlank();
        assertThat(secondPreview.get("timelineToken").asText()).isEqualTo(emptyToken);
        assertThat(firstPreview.get("currentPlanCode").isNull()).isTrue();
        assertThat(firstPreview.get("upcomingPlans")).isEmpty();
        assertThat(firstPreview.get("pendingSamePlanOrderCount").asLong()).isZero();

        Instant previewStartsAt = Instant.parse(firstPreview.get("startsAt").asText());
        Instant previewEndsAt = Instant.parse(firstPreview.get("endsAt").asText());
        assertThat(previewStartsAt)
                .isBetween(beforePreview.minusSeconds(5), beforePreview.plusSeconds(5));
        assertThat(Duration.between(previewStartsAt, previewEndsAt)).isEqualTo(Duration.ofDays(30));

        JsonNode history = assign(student.getId(), """
                {
                  "planCode": "PRO",
                  "reason": "First free plan grant",
                  "timelineToken": "%s"
                }
                """.formatted(emptyToken));

        assertThat(history.get("currentPlan").get("planCode").asText()).isEqualTo("PRO");
        assertThat(history.get("currentPlan").get("source").asText()).isEqualTo("ADMIN_GRANT");
        assertThat(history.get("nextPlan").isNull()).isTrue();
        assertThat(history.get("subscriptions")).hasSize(1);
        assertThat(history.get("subscriptions").get(0).get("state").asText()).isEqualTo("ACTIVE");
        assertThat(history.get("subscriptions").get(0).get("grantedByName").asText())
                .isEqualTo("ADMIN User");
        assertThat(history.get("subscriptions").get(0).get("grantReason").asText())
                .isEqualTo("First free plan grant");

        List<Subscription> subscriptions = subscriptionRepository.findByUserOrderByStartsAtDescIdDesc(student);
        assertThat(subscriptions).hasSize(1);
        Subscription granted = subscriptions.getFirst();
        assertThat(granted.getPlanCode()).isEqualTo(PlanCode.PRO);
        assertThat(granted.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(granted.getSource()).isEqualTo(SubscriptionSource.ADMIN_GRANT);
        assertThat(granted.getOrder()).isNull();
        assertThat(granted.getGrantedBy().getId()).isEqualTo(admin.getId());
        assertThat(granted.getGrantReason()).isEqualTo("First free plan grant");
        assertThat(granted.getStartsAt()).isBetween(beforePreview.minusSeconds(5), Instant.now().plusSeconds(5));
        assertThat(Duration.between(granted.getStartsAt(), granted.getEndsAt())).isEqualTo(Duration.ofDays(30));
    }

    @Test
    void assigningProToVipStartsAtVipEnd() throws Exception {
        User student = saveUser("vip-student@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant vipEndsAt = now.plus(10, ChronoUnit.DAYS);
        Subscription vip = savePurchasedSubscription(student, PlanCode.VIP,
                now.minus(1, ChronoUnit.DAYS), vipEndsAt);

        JsonNode preview = preview(student.getId(), """
                {"planCode": "PRO", "durationDays": 30}
                """);
        assertThat(Instant.parse(preview.get("startsAt").asText())).isEqualTo(vipEndsAt);
        assertThat(preview.get("currentPlanCode").asText()).isEqualTo("VIP");
        assertThat(Instant.parse(preview.get("currentPlanEndsAt").asText())).isEqualTo(vipEndsAt);
        assertThat(preview.get("upcomingPlans")).isEmpty();

        JsonNode history = assign(student.getId(), """
                {
                  "planCode": "PRO",
                  "durationDays": 30,
                  "reason": "Append PRO after paid VIP",
                  "timelineToken": "%s"
                }
                """.formatted(preview.get("timelineToken").asText()));

        assertThat(history.get("currentPlan").get("planCode").asText()).isEqualTo("VIP");
        assertThat(history.get("nextPlan").get("planCode").asText()).isEqualTo("PRO");
        assertThat(Instant.parse(history.get("nextPlan").get("startsAt").asText())).isEqualTo(vipEndsAt);
        assertThat(history.get("subscriptions")).hasSize(2);
        assertThat(history.get("subscriptions").get(0).get("planCode").asText()).isEqualTo("PRO");
        assertThat(history.get("subscriptions").get(0).get("state").asText()).isEqualTo("UPCOMING");
        assertThat(history.get("subscriptions").get(0).get("source").asText()).isEqualTo("ADMIN_GRANT");
        assertThat(history.get("subscriptions").get(1).get("planCode").asText()).isEqualTo("VIP");
        assertThat(history.get("subscriptions").get(1).get("state").asText()).isEqualTo("ACTIVE");
        assertThat(history.get("subscriptions").get(1).get("source").asText()).isEqualTo("PURCHASE");
        assertThat(history.get("subscriptions").get(1).get("orderPublicId").asText()).isNotBlank();

        List<Subscription> subscriptions = subscriptionRepository.findByUserOrderByStartsAtDescIdDesc(student);
        assertThat(subscriptions).hasSize(2);
        Subscription pro = subscriptions.stream()
                .filter(subscription -> subscription.getPlanCode() == PlanCode.PRO)
                .findFirst()
                .orElseThrow();
        assertThat(pro.getStartsAt()).isEqualTo(vipEndsAt);
        assertThat(pro.getEndsAt()).isEqualTo(vipEndsAt.plus(30, ChronoUnit.DAYS));

        Subscription unchangedVip = subscriptionRepository.findById(vip.getId()).orElseThrow();
        assertThat(unchangedVip.getPlanCode()).isEqualTo(PlanCode.VIP);
        assertThat(unchangedVip.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(unchangedVip.getStartsAt()).isEqualTo(vip.getStartsAt());
        assertThat(unchangedVip.getEndsAt()).isEqualTo(vipEndsAt);
    }

    @Test
    void contiguousSamePlanAssignmentAppendsInsteadOfOverwriting() throws Exception {
        User student = saveUser("same-plan-student@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Subscription existingPro = saveAdminGrantedSubscription(student, PlanCode.PRO,
                now.minus(1, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));

        JsonNode preview = preview(student.getId(), """
                {"planCode": "PRO", "durationDays": 30}
                """);
        assertThat(Instant.parse(preview.get("startsAt").asText())).isEqualTo(existingPro.getEndsAt());
        assertThat(Instant.parse(preview.get("currentPlanEndsAt").asText())).isEqualTo(existingPro.getEndsAt());

        JsonNode history = assign(student.getId(), """
                {
                  "planCode": "PRO",
                  "durationDays": 30,
                  "reason": "Extend contiguous PRO window",
                  "timelineToken": "%s"
                }
                """.formatted(preview.get("timelineToken").asText()));

        assertThat(history.get("currentPlan").get("planCode").asText()).isEqualTo("PRO");
        assertThat(Instant.parse(history.get("currentPlan").get("endsAt").asText()))
                .isEqualTo(existingPro.getEndsAt());
        assertThat(history.get("nextPlan").get("planCode").asText()).isEqualTo("PRO");
        assertThat(Instant.parse(history.get("nextPlan").get("startsAt").asText()))
                .isEqualTo(existingPro.getEndsAt());
        assertThat(history.get("subscriptions")).hasSize(2);

        Subscription unchanged = subscriptionRepository.findById(existingPro.getId()).orElseThrow();
        assertThat(unchanged.getStartsAt()).isEqualTo(existingPro.getStartsAt());
        assertThat(unchanged.getEndsAt()).isEqualTo(existingPro.getEndsAt());
        assertThat(unchanged.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);

        List<Subscription> subscriptions = subscriptionRepository.findByUserOrderByStartsAtDescIdDesc(student);
        assertThat(subscriptions).hasSize(2);
        Subscription appended = subscriptions.stream()
                .filter(subscription -> !subscription.getId().equals(existingPro.getId()))
                .findFirst()
                .orElseThrow();
        assertThat(appended.getStartsAt()).isEqualTo(existingPro.getEndsAt());
        assertThat(appended.getEndsAt()).isEqualTo(existingPro.getEndsAt().plus(30, ChronoUnit.DAYS));
    }

    @Test
    void assignmentToNonStudentIsRejected() throws Exception {
        User teacher = saveUser("plan-teacher@example.com", UserRole.TEACHER, AccountOrigin.ADMIN_CREATED);

        mockMvc.perform(post("/api/admin/students/{userId}/subscriptions/preview", teacher.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planCode": "PRO", "durationDays": 30}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Student not found."));

        mockMvc.perform(post("/api/admin/students/{userId}/subscriptions", teacher.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "planCode": "PRO",
                                  "durationDays": 30,
                                  "reason": "Grant to a non-student",
                                  "timelineToken": "stale"
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Student not found."));

        assertThat(subscriptionRepository.findByUserOrderByStartsAtDescIdDesc(teacher)).isEmpty();
    }

    @Test
    void staleTimelineTokenReturnsConflict() throws Exception {
        User student = saveUser("stale-student@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        JsonNode preview = preview(student.getId(), """
                {"planCode": "PRO"}
                """);

        Instant now = Instant.now();
        saveAdminGrantedSubscription(student, PlanCode.VIP,
                now.plus(1, ChronoUnit.HOURS), now.plus(31, ChronoUnit.DAYS));

        mockMvc.perform(post("/api/admin/students/{userId}/subscriptions", student.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "planCode": "PRO",
                                  "durationDays": 30,
                                  "reason": "Stale token request",
                                  "timelineToken": "%s"
                                }
                                """.formatted(preview.get("timelineToken").asText())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Plan timeline changed. Review the new schedule."));

        assertThat(subscriptionRepository.findByUserOrderByStartsAtDescIdDesc(student)).hasSize(1);
    }

    @Test
    void proPlusRejectedForSelfRegisteredStudent() throws Exception {
        User student = saveUser("self-student@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);

        mockMvc.perform(post("/api/admin/students/{userId}/subscriptions/preview", student.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planCode": "PRO_PLUS", "durationDays": 30}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("PRO_PLUS is only available for teacher-created students."));

        mockMvc.perform(post("/api/admin/students/{userId}/subscriptions", student.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "planCode": "PRO_PLUS",
                                  "durationDays": 30,
                                  "reason": "Ineligible pro plus grant",
                                  "timelineToken": "stale"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("PRO_PLUS is only available for teacher-created students."));

        assertThat(subscriptionRepository.findByUserOrderByStartsAtDescIdDesc(student)).isEmpty();
    }

    @Test
    void previewReportsPendingSamePlanOrderCount() throws Exception {
        User student = saveUser("pending-student@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        savePendingPlanOrder(student, PlanCode.PRO);

        JsonNode preview = preview(student.getId(), """
                {"planCode": "PRO", "durationDays": 30}
                """);
        assertThat(preview.get("pendingSamePlanOrderCount").asLong()).isEqualTo(1);

        JsonNode otherPlanPreview = preview(student.getId(), """
                {"planCode": "VIP", "durationDays": 30}
                """);
        assertThat(otherPlanPreview.get("pendingSamePlanOrderCount").asLong()).isZero();
    }

    @Test
    void cancelOwnAdminGrant() throws Exception {
        User student = saveUser("cancel-own@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Subscription pro = saveAdminGrantedSubscription(student, PlanCode.PRO,
                now.minus(1, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));
        Subscription upcomingVip = saveAdminGrantedSubscription(student, PlanCode.VIP,
                now.plus(10, ChronoUnit.DAYS), now.plus(20, ChronoUnit.DAYS));

        cacheManager.getCache(CacheNames.COURSE_ACCESS)
                .put(CacheKeySupport.courseAccess(student.getId()), "stale-access");
        cacheManager.getCache(CacheNames.STUDENT_DASHBOARD)
                .put(CacheKeySupport.studentDashboard(student.getId()), "stale-dashboard");
        cacheManager.getCache(CacheNames.ADMIN_DASHBOARD)
                .put(CacheKeySupport.adminDashboard(), "stale-admin-dashboard");

        JsonNode history = cancel(student.getId(), pro.getId(), """
                {"reason": "Student requested removal"}
                """);

        assertThat(history.get("currentPlan").isNull()).isTrue();
        assertThat(history.get("nextPlan").get("planCode").asText()).isEqualTo("VIP");
        assertThat(Instant.parse(history.get("nextPlan").get("startsAt").asText()))
                .isEqualTo(upcomingVip.getStartsAt());

        JsonNode cancelled = findSubscription(history, pro.getId());
        assertThat(cancelled.get("state").asText()).isEqualTo("CANCELLED");
        assertThat(cancelled.get("cancelledByName").asText()).isEqualTo("ADMIN User");
        assertThat(cancelled.get("cancelledAt").isNull()).isFalse();
        assertThat(cancelled.get("cancelReason").asText()).isEqualTo("Student requested removal");

        Subscription persisted = subscriptionRepository.findById(pro.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(SubscriptionStatus.CANCELLED);
        assertThat(persisted.getCancelledBy().getId()).isEqualTo(admin.getId());
        assertThat(persisted.getCancelledAt()).isNotNull();
        assertThat(persisted.getCancelReason()).isEqualTo("Student requested removal");

        Subscription unchangedVip = subscriptionRepository.findById(upcomingVip.getId()).orElseThrow();
        assertThat(unchangedVip.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(unchangedVip.getStartsAt()).isEqualTo(upcomingVip.getStartsAt());
        assertThat(unchangedVip.getEndsAt()).isEqualTo(upcomingVip.getEndsAt());

        assertThat(cacheManager.getCache(CacheNames.COURSE_ACCESS)
                .get(CacheKeySupport.courseAccess(student.getId()))).isNull();
        assertThat(cacheManager.getCache(CacheNames.STUDENT_DASHBOARD)
                .get(CacheKeySupport.studentDashboard(student.getId()))).isNull();
        assertThat(cacheManager.getCache(CacheNames.ADMIN_DASHBOARD)
                .get(CacheKeySupport.adminDashboard())).isNull();
    }

    @Test
    void cancelUpcomingAdminGrantLeavesEarlierAndLaterWindowsIntact() throws Exception {
        User student = saveUser("cancel-upcoming@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Subscription activePro = saveAdminGrantedSubscription(student, PlanCode.PRO,
                now.minus(1, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));
        Subscription upcomingVip = saveAdminGrantedSubscription(student, PlanCode.VIP,
                now.plus(10, ChronoUnit.DAYS), now.plus(20, ChronoUnit.DAYS));
        Subscription laterPro = saveAdminGrantedSubscription(student, PlanCode.PRO,
                now.plus(20, ChronoUnit.DAYS), now.plus(30, ChronoUnit.DAYS));

        JsonNode history = cancel(student.getId(), upcomingVip.getId(), """
                {"reason": "Remove upcoming VIP window"}
                """);

        assertThat(history.get("currentPlan").get("planCode").asText()).isEqualTo("PRO");
        assertThat(history.get("nextPlan").get("planCode").asText()).isEqualTo("PRO");
        assertThat(Instant.parse(history.get("nextPlan").get("startsAt").asText()))
                .isEqualTo(laterPro.getStartsAt());

        Subscription cancelledVip = subscriptionRepository.findById(upcomingVip.getId()).orElseThrow();
        assertThat(cancelledVip.getStatus()).isEqualTo(SubscriptionStatus.CANCELLED);

        Subscription unchangedActive = subscriptionRepository.findById(activePro.getId()).orElseThrow();
        assertThat(unchangedActive.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(unchangedActive.getStartsAt()).isEqualTo(activePro.getStartsAt());
        assertThat(unchangedActive.getEndsAt()).isEqualTo(activePro.getEndsAt());

        Subscription unchangedLater = subscriptionRepository.findById(laterPro.getId()).orElseThrow();
        assertThat(unchangedLater.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(unchangedLater.getStartsAt()).isEqualTo(laterPro.getStartsAt());
        assertThat(unchangedLater.getEndsAt()).isEqualTo(laterPro.getEndsAt());
    }

    @Test
    void cancelWrongStudentReturnsNotFound() throws Exception {
        User owner = saveUser("cancel-owner@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        User other = saveUser("cancel-other@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        Instant now = Instant.now();
        Subscription grant = saveAdminGrantedSubscription(owner, PlanCode.PRO,
                now.minus(1, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));

        mockMvc.perform(post("/api/admin/students/{userId}/subscriptions/{subscriptionId}/cancel",
                                other.getId(), grant.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason": "Wrong student cancellation"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Subscription not found."));

        assertThat(subscriptionRepository.findById(grant.getId()).orElseThrow().getStatus())
                .isEqualTo(SubscriptionStatus.ACTIVE);
    }

    @Test
    void cancelPurchasedSubscriptionRejected() throws Exception {
        User student = saveUser("cancel-purchased@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        Instant now = Instant.now();
        Subscription purchased = savePurchasedSubscription(student, PlanCode.PRO,
                now.minus(1, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));

        mockMvc.perform(post("/api/admin/students/{userId}/subscriptions/{subscriptionId}/cancel",
                                student.getId(), purchased.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason": "Try cancelling a purchase"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Purchased plan subscriptions cannot be cancelled from Admin."));

        assertThat(subscriptionRepository.findById(purchased.getId()).orElseThrow().getStatus())
                .isEqualTo(SubscriptionStatus.ACTIVE);
    }

    @Test
    void cancelExpiredOrCancelledRejected() throws Exception {
        User student = saveUser("cancel-inactive@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        Instant now = Instant.now();
        Subscription expired = saveAdminGrantedSubscription(student, PlanCode.PRO,
                now.minus(20, ChronoUnit.DAYS), now.minus(10, ChronoUnit.DAYS));
        Subscription alreadyCancelled = saveAdminGrantedSubscription(student, PlanCode.VIP,
                now.minus(1, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));
        alreadyCancelled.setStatus(SubscriptionStatus.CANCELLED);
        alreadyCancelled.setCancelledBy(admin);
        alreadyCancelled.setCancelledAt(now);
        alreadyCancelled.setCancelReason("Prior cancellation");
        subscriptionRepository.save(alreadyCancelled);

        for (Subscription subscription : List.of(expired, alreadyCancelled)) {
            mockMvc.perform(post("/api/admin/students/{userId}/subscriptions/{subscriptionId}/cancel",
                                    student.getId(), subscription.getId())
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"reason": "Try cancelling inactive window"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message")
                            .value("Only active Admin-granted subscriptions can be cancelled."));
        }

        assertThat(subscriptionRepository.findById(expired.getId()).orElseThrow().getStatus())
                .isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(subscriptionRepository.findById(alreadyCancelled.getId()).orElseThrow().getCancelReason())
                .isEqualTo("Prior cancellation");
    }

    private JsonNode cancel(Long studentId, Long subscriptionId, String body) throws Exception {
        MvcResult result = mockMvc.perform(post(
                                "/api/admin/students/{userId}/subscriptions/{subscriptionId}/cancel",
                                studentId, subscriptionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode findSubscription(JsonNode history, Long subscriptionId) {
        for (JsonNode row : history.get("subscriptions")) {
            if (row.get("id").asLong() == subscriptionId) {
                return row;
            }
        }
        throw new AssertionError("Subscription " + subscriptionId + " was not present in history.");
    }

    private JsonNode preview(Long studentId, String body) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/students/{userId}/subscriptions/preview", studentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode assign(Long studentId, String body) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/students/{userId}/subscriptions", studentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private Subscription savePurchasedSubscription(User student, PlanCode planCode,
                                                   Instant startsAt, Instant endsAt) {
        Subscription subscription = new Subscription();
        subscription.setUser(student);
        subscription.setPlanCode(planCode);
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setSource(SubscriptionSource.PURCHASE);
        subscription.setStartsAt(startsAt);
        subscription.setEndsAt(endsAt);
        subscription.setOrder(savePaidPlanOrder(student, planCode));
        return subscriptionRepository.save(subscription);
    }

    private Subscription saveAdminGrantedSubscription(User student, PlanCode planCode,
                                                      Instant startsAt, Instant endsAt) {
        Subscription subscription = new Subscription();
        subscription.setUser(student);
        subscription.setPlanCode(planCode);
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setSource(SubscriptionSource.ADMIN_GRANT);
        subscription.setStartsAt(startsAt);
        subscription.setEndsAt(endsAt);
        subscription.setGrantedBy(admin);
        subscription.setGrantReason("Existing admin grant");
        return subscriptionRepository.save(subscription);
    }

    private Order savePaidPlanOrder(User student, PlanCode planCode) {
        Order order = new Order();
        order.setUser(student);
        order.setOrderType(OrderType.PLAN_SUBSCRIPTION);
        order.setStatus(OrderStatus.PAID);
        order.setOriginalAmountVnd(500_000L);
        order.setDiscountAmountVnd(0L);
        order.setFinalAmountVnd(500_000L);
        order.setPaymentProvider(PaymentProvider.INTERNAL);
        order.setPaidAt(Instant.now());
        order.setExpiresAt(Instant.now().plusSeconds(900));

        OrderItem item = new OrderItem();
        item.setProductType(OrderItemProductType.PLAN);
        item.setPlanCode(planCode);
        item.setItemNameSnapshot(planCode.name());
        item.setUnitAmountVnd(500_000L);
        item.setQuantity(1);
        item.setTotalAmountVnd(500_000L);
        order.addItem(item);

        return orderRepository.save(order);
    }

    private void savePendingPlanOrder(User student, PlanCode planCode) {
        Order order = new Order();
        order.setUser(student);
        order.setOrderType(OrderType.PLAN_SUBSCRIPTION);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setOriginalAmountVnd(500_000L);
        order.setDiscountAmountVnd(0L);
        order.setFinalAmountVnd(500_000L);
        order.setPaymentProvider(PaymentProvider.INTERNAL);
        order.setExpiresAt(Instant.now().plusSeconds(900));

        OrderItem item = new OrderItem();
        item.setProductType(OrderItemProductType.PLAN);
        item.setPlanCode(planCode);
        item.setItemNameSnapshot(planCode.name());
        item.setUnitAmountVnd(500_000L);
        item.setQuantity(1);
        item.setTotalAmountVnd(500_000L);
        order.addItem(item);

        orderRepository.save(order);
    }

    private User saveUser(String email, UserRole role, AccountOrigin origin) {
        User user = new User();
        user.setEmail(email);
        user.setFullName(role.name() + " User");
        user.setPasswordHash(passwordEncoder.encode("Password123!"));
        user.setRole(role);
        user.setActive(true);
        user.setAccountOrigin(origin);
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
