package com.learne.backend.monetization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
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
import com.learne.backend.testsupport.TestDatabaseCleaner;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@ActiveProfiles("test")
@AutoConfigureMockMvc
@SpringBootTest
class StudentPlanUpgradeApiTests {
    private static final String CANCEL_REASON = "Upgraded to PRO immediately.";

    @Autowired private UserRepository userRepository;
    @Autowired private SubscriptionRepository subscriptionRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private CacheManager cacheManager;
    @Autowired private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        TestDatabaseCleaner.clean(jdbcTemplate, cacheManager);
    }

    @Test
    void upgradeNowMovesQueuedPurchasedPro() throws Exception {
        User student = saveUser("upgrade-student@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        String studentToken = loginAndGetAccessToken(student.getEmail());
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant vipStartsAt = now.minus(10, ChronoUnit.DAYS);
        Instant vipEndsAt = now.plus(20, ChronoUnit.DAYS);
        Subscription vip = savePurchasedSubscription(student, PlanCode.VIP, vipStartsAt, vipEndsAt);
        Instant proStartsAt = vipEndsAt;
        Instant proEndsAt = proStartsAt.plus(30, ChronoUnit.DAYS);
        Subscription pro = savePurchasedSubscription(student, PlanCode.PRO, proStartsAt, proEndsAt);
        Instant beforeUpgrade = Instant.now();

        cacheManager.getCache(CacheNames.COURSE_ACCESS)
                .put(CacheKeySupport.courseAccess(student.getId()), "stale-access");
        cacheManager.getCache(CacheNames.STUDENT_DASHBOARD)
                .put(CacheKeySupport.studentDashboard(student.getId()), "stale-dashboard");
        cacheManager.getCache(CacheNames.ADMIN_DASHBOARD)
                .put(CacheKeySupport.adminDashboard(), "stale-admin-dashboard");

        mockMvc.perform(post("/api/student/subscriptions/{subscriptionId}/upgrade-now", pro.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.planCode").value("PRO"))
                .andExpect(jsonPath("$.activePlans", hasSize(1)))
                .andExpect(jsonPath("$.activePlans[0].planCode").value("PRO"))
                .andExpect(jsonPath("$.upcomingPlans", hasSize(0)))
                .andExpect(jsonPath("$.upgradeOffer").value(org.hamcrest.Matchers.nullValue()));

        Subscription upgraded = subscriptionRepository.findById(pro.getId()).orElseThrow();
        assertThat(upgraded.getPlanCode()).isEqualTo(PlanCode.PRO);
        assertThat(upgraded.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(upgraded.getSource()).isEqualTo(SubscriptionSource.PURCHASE);
        assertThat(upgraded.getStartsAt())
                .isBetween(beforeUpgrade.minusSeconds(5), Instant.now().plusSeconds(5));
        assertThat(Duration.between(upgraded.getStartsAt(), upgraded.getEndsAt()))
                .isEqualTo(Duration.between(proStartsAt, proEndsAt));
        assertThat(upgraded.getOriginalStartsAt()).isEqualTo(proStartsAt);
        assertThat(upgraded.getOriginalEndsAt()).isEqualTo(proEndsAt);
        assertThat(upgraded.getActivatedEarlyAt()).isNotNull();
        assertThat(upgraded.getActivatedEarlyBy().getId()).isEqualTo(student.getId());

        Subscription cancelledVip = subscriptionRepository.findById(vip.getId()).orElseThrow();
        assertThat(cancelledVip.getStatus()).isEqualTo(SubscriptionStatus.CANCELLED);
        assertThat(cancelledVip.getCancelledBy().getId()).isEqualTo(student.getId());
        assertThat(cancelledVip.getCancelledAt()).isNotNull();
        assertThat(cancelledVip.getCancelReason()).isEqualTo(CANCEL_REASON);
        assertThat(cancelledVip.getStartsAt()).isEqualTo(vipStartsAt);
        assertThat(cancelledVip.getEndsAt()).isEqualTo(vipEndsAt);

        assertThat(cacheManager.getCache(CacheNames.COURSE_ACCESS)
                .get(CacheKeySupport.courseAccess(student.getId()))).isNull();
        assertThat(cacheManager.getCache(CacheNames.STUDENT_DASHBOARD)
                .get(CacheKeySupport.studentDashboard(student.getId()))).isNull();
        assertThat(cacheManager.getCache(CacheNames.ADMIN_DASHBOARD)
                .get(CacheKeySupport.adminDashboard())).isNull();
    }

    @Test
    void rejectsAdminGrantedVip() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN, AccountOrigin.ADMIN_CREATED);
        User student = saveUser("granted-vip@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        String studentToken = loginAndGetAccessToken(student.getEmail());
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Subscription vip = saveAdminGrantedSubscription(student, admin, PlanCode.VIP,
                now.minus(1, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));
        Subscription pro = savePurchasedSubscription(student, PlanCode.PRO,
                now.plus(10, ChronoUnit.DAYS), now.plus(40, ChronoUnit.DAYS));

        mockMvc.perform(post("/api/student/subscriptions/{subscriptionId}/upgrade-now", pro.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Only a single active purchased VIP subscription can be upgraded."));

        assertThat(subscriptionRepository.findById(vip.getId()).orElseThrow().getStatus())
                .isEqualTo(SubscriptionStatus.ACTIVE);
        Subscription unchangedPro = subscriptionRepository.findById(pro.getId()).orElseThrow();
        assertThat(unchangedPro.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(unchangedPro.getStartsAt()).isEqualTo(pro.getStartsAt());
        assertThat(unchangedPro.getOriginalStartsAt()).isNull();
        assertThat(unchangedPro.getActivatedEarlyAt()).isNull();
    }

    @Test
    void rejectsAdminGrantedPro() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN, AccountOrigin.ADMIN_CREATED);
        User student = saveUser("granted-pro@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        String studentToken = loginAndGetAccessToken(student.getEmail());
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Subscription vip = savePurchasedSubscription(student, PlanCode.VIP,
                now.minus(1, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));
        Subscription pro = saveAdminGrantedSubscription(student, admin, PlanCode.PRO,
                now.plus(10, ChronoUnit.DAYS), now.plus(40, ChronoUnit.DAYS));

        mockMvc.perform(post("/api/student/subscriptions/{subscriptionId}/upgrade-now", pro.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Only a purchased PRO subscription can be activated early."));

        assertThat(subscriptionRepository.findById(vip.getId()).orElseThrow().getStatus())
                .isEqualTo(SubscriptionStatus.ACTIVE);
        Subscription unchangedPro = subscriptionRepository.findById(pro.getId()).orElseThrow();
        assertThat(unchangedPro.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(unchangedPro.getStartsAt()).isEqualTo(pro.getStartsAt());
        assertThat(unchangedPro.getActivatedEarlyAt()).isNull();
    }

    @Test
    void rejectsMultipleActiveOrUpcomingPlans() throws Exception {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);

        User twoUpcoming = saveUser("two-upcoming@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        String twoUpcomingToken = loginAndGetAccessToken(twoUpcoming.getEmail());
        savePurchasedSubscription(twoUpcoming, PlanCode.VIP,
                now.minus(1, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));
        Subscription firstPro = savePurchasedSubscription(twoUpcoming, PlanCode.PRO,
                now.plus(10, ChronoUnit.DAYS), now.plus(40, ChronoUnit.DAYS));
        savePurchasedSubscription(twoUpcoming, PlanCode.VIP,
                now.plus(40, ChronoUnit.DAYS), now.plus(70, ChronoUnit.DAYS));

        mockMvc.perform(post("/api/student/subscriptions/{subscriptionId}/upgrade-now", firstPro.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + twoUpcomingToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Only one upcoming PRO subscription can be activated early."));

        User twoActive = saveUser("two-active@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        String twoActiveToken = loginAndGetAccessToken(twoActive.getEmail());
        savePurchasedSubscription(twoActive, PlanCode.VIP,
                now.minus(1, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));
        savePurchasedSubscription(twoActive, PlanCode.VIP,
                now.minus(2, ChronoUnit.DAYS), now.plus(20, ChronoUnit.DAYS));
        Subscription upcomingPro = savePurchasedSubscription(twoActive, PlanCode.PRO,
                now.plus(20, ChronoUnit.DAYS), now.plus(50, ChronoUnit.DAYS));

        mockMvc.perform(post("/api/student/subscriptions/{subscriptionId}/upgrade-now", upcomingPro.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + twoActiveToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Only a single active purchased VIP subscription can be upgraded."));
    }

    @Test
    void rejectsAlreadyStartedTarget() throws Exception {
        User student = saveUser("started-pro@example.com", UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        String studentToken = loginAndGetAccessToken(student.getEmail());
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Subscription vip = savePurchasedSubscription(student, PlanCode.VIP,
                now.minus(20, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));
        Subscription pro = savePurchasedSubscription(student, PlanCode.PRO,
                now.minus(2, ChronoUnit.DAYS), now.plus(28, ChronoUnit.DAYS));

        mockMvc.perform(post("/api/student/subscriptions/{subscriptionId}/upgrade-now", pro.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Only an upcoming PRO subscription can be activated early."));

        assertThat(subscriptionRepository.findById(vip.getId()).orElseThrow().getStatus())
                .isEqualTo(SubscriptionStatus.ACTIVE);
        Subscription unchangedPro = subscriptionRepository.findById(pro.getId()).orElseThrow();
        assertThat(unchangedPro.getStartsAt()).isEqualTo(pro.getStartsAt());
        assertThat(unchangedPro.getEndsAt()).isEqualTo(pro.getEndsAt());
        assertThat(unchangedPro.getActivatedEarlyAt()).isNull();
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

    private Subscription saveAdminGrantedSubscription(User student, User admin, PlanCode planCode,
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
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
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
