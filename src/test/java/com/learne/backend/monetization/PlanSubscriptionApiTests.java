package com.learne.backend.monetization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import com.learne.backend.monetization.repository.CouponRedemptionRepository;
import com.learne.backend.monetization.repository.OrderRepository;
import com.learne.backend.monetization.repository.SubscriptionRepository;
import com.learne.backend.monetization.service.PaymentConfirmationMailService;
import com.learne.backend.testsupport.TestDatabaseCleaner;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.NestedTestConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@ActiveProfiles("test")
@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "app.monetization.plans.vip-price-vnd=200000",
        "app.monetization.plans.pro-price-vnd=500000",
        "app.monetization.plans.pro-plus-price-vnd=350000"
})
@org.springframework.test.context.bean.override.mockito.MockitoBean(types = com.learne.backend.monetization.service.PaymentConfirmationMailService.class)
class PlanSubscriptionApiTests {
    @Autowired private UserRepository userRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private SubscriptionRepository subscriptionRepository;
    @Autowired private CouponRedemptionRepository couponRedemptionRepository;
    @Autowired private PaymentConfirmationMailService paymentConfirmationMailService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        TestDatabaseCleaner.clean(jdbcTemplate);
    }

    @Test
    void activeSubscriptionCanBePersistedAndFound() {
        User student = saveUser("student@example.com", UserRole.STUDENT);
        Order order = savePaidPlanOrder(student, PlanCode.PRO);

        Subscription subscription = new Subscription();
        subscription.setUser(student);
        subscription.setPlanCode(PlanCode.PRO);
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setStartsAt(Instant.now().minusSeconds(60));
        subscription.setEndsAt(Instant.now().plusSeconds(3600));
        subscription.setOrder(order);

        subscriptionRepository.save(subscription);

        assertThat(subscriptionRepository.existsActivePlan(student, PlanCode.PRO, Instant.now())).isTrue();
    }

    @Test
    void futureStartingActiveSubscriptionIsNotCurrent() {
        User student = saveUser("future-student@example.com", UserRole.STUDENT);
        Order order = savePaidPlanOrder(student, PlanCode.PRO);
        Instant now = Instant.now();

        Subscription subscription = new Subscription();
        subscription.setUser(student);
        subscription.setPlanCode(PlanCode.PRO);
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setStartsAt(now.plusSeconds(3600));
        subscription.setEndsAt(now.plusSeconds(7200));
        subscription.setOrder(order);

        subscriptionRepository.save(subscription);

        assertThat(subscriptionRepository.existsActivePlan(student, PlanCode.PRO, now)).isFalse();
        assertThat(subscriptionRepository.findFirstByUserAndStatusAndEndsAtAfterOrderByEndsAtDesc(
                student,
                SubscriptionStatus.ACTIVE,
                now)).isEmpty();
        assertThat(subscriptionRepository.findByUserAndStatusAndEndsAtAfter(
                student,
                SubscriptionStatus.ACTIVE,
                now)).isEmpty();
    }

    @Test
    void studentCanCreateProOrderAndAdminMarkPaidCreatesSubscription() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        String studentToken = loginAndGetAccessToken(student.getEmail());

        MvcResult checkoutResult = mockMvc.perform(post("/api/student/checkout/plans/PRO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderType").value("PLAN_SUBSCRIPTION"))
                .andExpect(jsonPath("$.finalAmountVnd").value(500000))
                .andExpect(jsonPath("$.paymentProvider").value("INTERNAL"))
                .andExpect(jsonPath("$.paymentInstructions").value(nullValue()))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].productType").value("PLAN"))
                .andExpect(jsonPath("$.items[0].planCode").value("PRO"))
                .andReturn();
        long orderId = objectMapper.readTree(checkoutResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/admin/orders/%d/mark-paid".formatted(orderId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        mockMvc.perform(get("/api/student/subscription")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.planCode").value("PRO"))
                .andExpect(jsonPath("$.aiDailyLimit").value(150))
                .andExpect(jsonPath("$.aiUsedToday").value(0));
        assertThat(subscriptionRepository.count()).isEqualTo(1);

        mockMvc.perform(post("/api/admin/orders/%d/mark-paid".formatted(orderId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
        assertThat(subscriptionRepository.count()).isEqualTo(1);
    }

    @Test
    void expiredSubscriptionAllowsFreshPlanCheckout() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        String studentToken = loginAndGetAccessToken(student.getEmail());

        MvcResult firstCheckoutResult = mockMvc.perform(post("/api/student/checkout/plans/PRO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isCreated())
                .andReturn();
        long firstOrderId = objectMapper.readTree(firstCheckoutResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/admin/orders/%d/mark-paid".formatted(firstOrderId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
        String originalDedupeKey = jdbcTemplate.queryForObject(
                "select dedupe_key from orders where id = ?",
                String.class,
                firstOrderId);
        assertThat(originalDedupeKey).isNotBlank();

        Instant expiredAt = Instant.now().minusSeconds(60);
        jdbcTemplate.update("update subscriptions set starts_at = ?, ends_at = ? where user_id = ?",
                expiredAt.minusSeconds(3600),
                expiredAt,
                student.getId());

        MvcResult secondCheckoutResult = mockMvc.perform(post("/api/student/checkout/plans/PRO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isCreated())
                .andReturn();
        long secondOrderId = objectMapper.readTree(secondCheckoutResult.getResponse().getContentAsString()).get("id").asLong();

        assertThat(secondOrderId).isNotEqualTo(firstOrderId);
    }

    @Test
    void duplicatePlanCheckoutWhilePendingReturnsExistingOrder() throws Exception {
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken(student.getEmail());

        MvcResult firstCheckoutResult = mockMvc.perform(post("/api/student/checkout/plans/PRO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.items[0].planCode").value("PRO"))
                .andReturn();
        long firstOrderId = objectMapper.readTree(firstCheckoutResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/student/checkout/plans/PRO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(firstOrderId))
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.items[0].planCode").value("PRO"));
    }

    @Test
    void duplicatePlanCheckoutWithCouponWhilePendingReturnsBadRequest() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        String studentToken = loginAndGetAccessToken(student.getEmail());
        createCoupon(adminToken, planCouponRequest("VIP20"));

        mockMvc.perform(post("/api/student/checkout/plans/VIP")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));

        mockMvc.perform(post("/api/student/checkout/plans/VIP")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "couponCode": "VIP20" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Pending order already exists."));

        Integer orderCount = jdbcTemplate.queryForObject("select count(*) from orders", Integer.class);
        assertThat(orderCount).isEqualTo(1);
    }

    @Test
    void duplicatePlanCheckoutWithDifferentCouponWhilePendingReturnsBadRequest() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        String studentToken = loginAndGetAccessToken(student.getEmail());
        createCoupon(adminToken, planCouponRequest("VIP20"));
        createCoupon(adminToken, planCouponRequest("VIP25"));

        mockMvc.perform(post("/api/student/checkout/plans/VIP")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "couponCode": "VIP20" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));

        mockMvc.perform(post("/api/student/checkout/plans/VIP")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "couponCode": "VIP25" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Pending order already exists."));

        Integer orderCount = jdbcTemplate.queryForObject("select count(*) from orders", Integer.class);
        assertThat(orderCount).isEqualTo(1);
    }

    @Test
    void subscriptionSummaryIncludesPeriod() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        String studentToken = loginAndGetAccessToken(student.getEmail());

        MvcResult checkoutResult = mockMvc.perform(post("/api/student/checkout/plans/PRO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(checkoutResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/admin/orders/%d/mark-paid".formatted(orderId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/student/subscription")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startsAt").exists())
                .andExpect(jsonPath("$.endsAt").exists());
    }

    @Test
    void subscriptionSummaryUsesStrongestActivePlanNotLatestEndingPlan() throws Exception {
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken(student.getEmail());
        Instant now = Instant.now();

        saveSubscription(student, PlanCode.PRO, now.minusSeconds(60), now.plusSeconds(3600));
        saveSubscription(student, PlanCode.VIP, now.minusSeconds(60), now.plusSeconds(7200));

        mockMvc.perform(get("/api/student/subscription")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.planCode").value("PRO"))
                .andExpect(jsonPath("$.aiDailyLimit").value(150));
    }

    @Test
    void subscriptionSummaryReportsProPlusEligibility() throws Exception {
        User selfRegistered = saveUser("self-registered@example.com", UserRole.STUDENT);
        String selfRegisteredToken = loginAndGetAccessToken(selfRegistered.getEmail());

        mockMvc.perform(get("/api/student/subscription")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + selfRegisteredToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proPlusEligible").value(false));

        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        User teacherCreated = new User();
        teacherCreated.setEmail("teacher-created@example.com");
        teacherCreated.setFullName("Teacher Created Student");
        teacherCreated.setPasswordHash(passwordEncoder.encode("Password123!"));
        teacherCreated.setRole(UserRole.STUDENT);
        teacherCreated.setActive(true);
        teacherCreated.setAccountOrigin(AccountOrigin.TEACHER_CREATED);
        teacherCreated.setOwnerTeacher(teacher);
        teacherCreated = userRepository.save(teacherCreated);
        String teacherCreatedToken = loginAndGetAccessToken(teacherCreated.getEmail());

        mockMvc.perform(get("/api/student/subscription")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherCreatedToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proPlusEligible").value(true));
    }

    @Test
    void selfRegisteredStudentCannotCheckoutProPlus() throws Exception {
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken(student.getEmail());

        mockMvc.perform(post("/api/student/checkout/plans/PRO_PLUS")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    void selfRegisteredStudentCannotPreviewProPlusCheckout() throws Exception {
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken(student.getEmail());

        mockMvc.perform(post("/api/student/checkout/preview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productType": "PLAN",
                                  "planCode": "PRO_PLUS"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("PRO_PLUS is only available for teacher-created students."));
    }

    @Test
    void teacherCreatedStudentCanCheckoutProPlus() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        User student = new User();
        student.setEmail("student@example.com");
        student.setFullName("Teacher Created Student");
        student.setPasswordHash(passwordEncoder.encode("Password123!"));
        student.setRole(UserRole.STUDENT);
        student.setActive(true);
        student.setAccountOrigin(AccountOrigin.TEACHER_CREATED);
        student.setOwnerTeacher(teacher);
        student = userRepository.save(student);
        String studentToken = loginAndGetAccessToken(student.getEmail());

        mockMvc.perform(post("/api/student/checkout/plans/PRO_PLUS")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderType").value("PLAN_SUBSCRIPTION"))
                .andExpect(jsonPath("$.finalAmountVnd").value(350000))
                .andExpect(jsonPath("$.items[0].productType").value("PLAN"))
                .andExpect(jsonPath("$.items[0].planCode").value("PRO_PLUS"));
    }

    @Test
    void ineligibleProPlusSettlementFailsClosedAndFlagsForReview() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        student.setAccountOrigin(AccountOrigin.SELF_REGISTERED);
        student = userRepository.save(student);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        long couponId = createCoupon(adminToken, couponRequest("PLUS20", "PRO_PLUS"));

        Order order = savePendingProPlusOrder(student, couponId);

        mockMvc.perform(post("/api/admin/orders/%d/mark-paid".formatted(order.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        assertThat(jdbcTemplate.queryForObject(
                "select settlement_review_required from orders where id = ?",
                Boolean.class,
                order.getId())).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                "select paid_at is not null from orders where id = ?",
                Boolean.class,
                order.getId())).isTrue();
        assertThat(subscriptionRepository.count()).isZero();
        assertThat(couponRedemptionRepository.count()).isZero();
        verify(paymentConfirmationMailService, never()).enqueue(any());
    }

    @Test
    void eligibleTeacherCreatedProPlusSettlementCreatesSubscription() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        User student = new User();
        student.setEmail("student@example.com");
        student.setFullName("Teacher Created Student");
        student.setPasswordHash(passwordEncoder.encode("Password123!"));
        student.setRole(UserRole.STUDENT);
        student.setActive(true);
        student.setAccountOrigin(AccountOrigin.TEACHER_CREATED);
        student.setOwnerTeacher(teacher);
        student = userRepository.save(student);
        String adminToken = loginAndGetAccessToken(admin.getEmail());

        Order order = savePendingProPlusOrder(student, null);

        mockMvc.perform(post("/api/admin/orders/%d/mark-paid".formatted(order.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        assertThat(jdbcTemplate.queryForObject(
                "select settlement_review_required from orders where id = ?",
                Boolean.class,
                order.getId())).isFalse();
        List<Subscription> subscriptions = subscriptionRepository.findByUserAndStatusAndEndsAtAfter(
                student,
                SubscriptionStatus.ACTIVE,
                Instant.now());
        assertThat(subscriptions).hasSize(1);
        assertThat(subscriptions.get(0).getPlanCode()).isEqualTo(PlanCode.PRO_PLUS);
        assertThat(subscriptions.get(0).getOrder().getId()).isEqualTo(order.getId());
        verify(paymentConfirmationMailService).enqueue(any(Order.class));
    }

    @Test
    void planCheckoutWithValidCouponStoresDiscountAndCouponId() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        String studentToken = loginAndGetAccessToken(student.getEmail());
        long couponId = createCoupon(adminToken, planCouponRequest("VIP20"));

        MvcResult checkoutResult = mockMvc.perform(post("/api/student/checkout/plans/VIP")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "couponCode": "VIP20" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.couponId").value(couponId))
                .andExpect(jsonPath("$.originalAmountVnd").value(200000))
                .andExpect(jsonPath("$.discountAmountVnd").value(40000))
                .andExpect(jsonPath("$.finalAmountVnd").value(160000))
                .andReturn();
        long orderId = objectMapper.readTree(checkoutResult.getResponse().getContentAsString()).get("id").asLong();

        Long storedCouponId = jdbcTemplate.queryForObject("select coupon_id from orders where id = ?", Long.class, orderId);
        Long storedDiscount = jdbcTemplate.queryForObject("select discount_amount_vnd from orders where id = ?", Long.class, orderId);
        assertThat(storedCouponId).isEqualTo(couponId);
        assertThat(storedDiscount).isEqualTo(40000L);
    }

    @Test
    void markPaidCreatesCouponRedemptionForDiscountedPlanOrder() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        String studentToken = loginAndGetAccessToken(student.getEmail());
        long couponId = createCoupon(adminToken, planCouponRequest("VIP20"));

        MvcResult checkoutResult = mockMvc.perform(post("/api/student/checkout/plans/VIP")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "couponCode": "VIP20" }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(checkoutResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/admin/orders/%d/mark-paid".formatted(orderId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        Integer redemptionCount = jdbcTemplate.queryForObject("""
                select count(*)
                from coupon_redemptions
                where coupon_id = ?
                  and user_id = ?
                  and order_id = ?
                  and discount_amount_vnd = 40000
                  and redeemed_at is not null
                """, Integer.class, couponId, student.getId(), orderId);
        assertThat(redemptionCount).isEqualTo(1);
    }

    @Test
    void repeatedMarkPaidDoesNotCreateDuplicateCouponRedemptionForDiscountedPlanOrder() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        String studentToken = loginAndGetAccessToken(student.getEmail());
        long couponId = createCoupon(adminToken, planCouponRequest("VIP20"));

        MvcResult checkoutResult = mockMvc.perform(post("/api/student/checkout/plans/VIP")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "couponCode": "VIP20" }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(checkoutResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/admin/orders/%d/mark-paid".formatted(orderId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
        mockMvc.perform(post("/api/admin/orders/%d/mark-paid".formatted(orderId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        Integer redemptionCount = jdbcTemplate.queryForObject(
                "select count(*) from coupon_redemptions where coupon_id = ? and order_id = ?",
                Integer.class,
                couponId,
                orderId);
        assertThat(redemptionCount).isEqualTo(1);
    }

    @Test
    void buyingProWhileVipActiveStartsProAtVipEnd() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        String studentToken = loginAndGetAccessToken(student.getEmail());
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant vipEndsAt = now.plus(10, ChronoUnit.DAYS);
        Subscription vip = saveSubscription(student, PlanCode.VIP, now.minus(1, ChronoUnit.DAYS), vipEndsAt);

        MvcResult checkoutResult = mockMvc.perform(post("/api/student/checkout/plans/PRO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(checkoutResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/admin/orders/%d/mark-paid".formatted(orderId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        Subscription purchasedPro = subscriptionForOrder(student, PlanCode.PRO, orderId);
        assertThat(purchasedPro.getSource()).isEqualTo(SubscriptionSource.PURCHASE);
        assertThat(purchasedPro.getStartsAt()).isEqualTo(vipEndsAt);
        assertThat(purchasedPro.getEndsAt()).isEqualTo(vipEndsAt.plus(30, ChronoUnit.DAYS));

        Subscription unchangedVip = subscriptionRepository.findById(vip.getId()).orElseThrow();
        assertThat(unchangedVip.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(unchangedVip.getEndsAt()).isEqualTo(vipEndsAt);
    }

    @Test
    void pendingSamePlanOrderPaidAfterAdminGrantIsQueued() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        String studentToken = loginAndGetAccessToken(student.getEmail());

        MvcResult checkoutResult = mockMvc.perform(post("/api/student/checkout/plans/PRO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(checkoutResult.getResponse().getContentAsString()).get("id").asLong();

        String timelineToken = previewPlan(student.getId(), adminToken, PlanCode.PRO).get("timelineToken").asText();
        assignPlan(student.getId(), adminToken, """
                {
                  "planCode": "PRO",
                  "durationDays": 30,
                  "reason": "Grant before pending order settlement",
                  "timelineToken": "%s"
                }
                """.formatted(timelineToken));

        Subscription granted = subscriptionRepository.findByUserOrderByStartsAtDescIdDesc(student).stream()
                .filter(subscription -> subscription.getSource() == SubscriptionSource.ADMIN_GRANT)
                .findFirst()
                .orElseThrow();
        Instant grantEndsAt = granted.getEndsAt();

        mockMvc.perform(post("/api/admin/orders/%d/mark-paid".formatted(orderId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        Subscription purchasedPro = subscriptionForOrder(student, PlanCode.PRO, orderId);
        assertThat(purchasedPro.getSource()).isEqualTo(SubscriptionSource.PURCHASE);
        assertThat(purchasedPro.getStartsAt()).isEqualTo(grantEndsAt);
        assertThat(purchasedPro.getEndsAt()).isEqualTo(grantEndsAt.plus(30, ChronoUnit.DAYS));

        Subscription unchangedGrant = subscriptionRepository.findById(granted.getId()).orElseThrow();
        assertThat(unchangedGrant.getSource()).isEqualTo(SubscriptionSource.ADMIN_GRANT);
        assertThat(unchangedGrant.getStartsAt()).isEqualTo(granted.getStartsAt());
        assertThat(unchangedGrant.getEndsAt()).isEqualTo(grantEndsAt);
    }

    @Test
    void paidPlanOrderAlwaysCreatesSubscription() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        String studentToken = loginAndGetAccessToken(student.getEmail());
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant existingEndsAt = now.plus(10, ChronoUnit.DAYS);

        MvcResult checkoutResult = mockMvc.perform(post("/api/student/checkout/plans/PRO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(checkoutResult.getResponse().getContentAsString()).get("id").asLong();
        saveSubscription(student, PlanCode.PRO, now.minus(1, ChronoUnit.DAYS), existingEndsAt);

        mockMvc.perform(post("/api/admin/orders/%d/mark-paid".formatted(orderId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        Subscription purchasedPro = subscriptionForOrder(student, PlanCode.PRO, orderId);
        assertThat(purchasedPro.getSource()).isEqualTo(SubscriptionSource.PURCHASE);
        assertThat(purchasedPro.getStartsAt()).isEqualTo(existingEndsAt);
        assertThat(purchasedPro.getEndsAt()).isEqualTo(existingEndsAt.plus(30, ChronoUnit.DAYS));
        assertThat(subscriptionRepository.findByUserOrderByStartsAtDescIdDesc(student)
                .stream()
                .filter(subscription -> subscription.getPlanCode() == PlanCode.PRO)
                .count()).isEqualTo(2);
    }

    @Test
    void upgradeNowAcceptedForPurchasedVip() throws Exception {
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken(student.getEmail());
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        saveSubscription(student, PlanCode.VIP, now.minus(1, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));

        mockMvc.perform(post("/api/student/checkout/plans/PRO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "upgradeNow": true }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.upgradeNow").value(true))
                .andExpect(jsonPath("$.finalAmountVnd").value(500000))
                .andExpect(jsonPath("$.items[0].planCode").value("PRO"));

        assertThat(jdbcTemplate.queryForObject(
                "select upgrade_now from orders where status = 'PENDING_PAYMENT'",
                Boolean.class)).isTrue();
    }

    @Test
    void upgradeNowRejectedForAdminGrantedVip() throws Exception {
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken(student.getEmail());
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Subscription vip = saveSubscription(student, PlanCode.VIP, now.minus(1, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));
        vip.setSource(SubscriptionSource.ADMIN_GRANT);
        vip.setOrder(null);
        subscriptionRepository.saveAndFlush(vip);

        mockMvc.perform(post("/api/student/checkout/plans/PRO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "upgradeNow": true }
                                """))
                .andExpect(status().isBadRequest());

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from orders where status = 'PENDING_PAYMENT'",
                Integer.class)).isZero();
    }

    @Test
    void pendingOrderUpgradeFlagCanBeUpdated() throws Exception {
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken(student.getEmail());
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        saveSubscription(student, PlanCode.VIP, now.minus(1, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));

        MvcResult firstResult = mockMvc.perform(post("/api/student/checkout/plans/PRO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.upgradeNow").value(false))
                .andReturn();
        JsonNode firstBody = objectMapper.readTree(firstResult.getResponse().getContentAsString());
        long orderId = firstBody.get("id").asLong();
        long amountVnd = firstBody.get("finalAmountVnd").asLong();
        String paymentReference = firstBody.get("paymentReference").isNull()
                ? null
                : firstBody.get("paymentReference").asText();

        MvcResult secondResult = mockMvc.perform(post("/api/student/checkout/plans/PRO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "upgradeNow": true }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(orderId))
                .andExpect(jsonPath("$.upgradeNow").value(true))
                .andExpect(jsonPath("$.finalAmountVnd").value(amountVnd))
                .andReturn();
        JsonNode secondBody = objectMapper.readTree(secondResult.getResponse().getContentAsString());
        assertThat(secondBody.get("paymentReference").isNull() ? null : secondBody.get("paymentReference").asText())
                .isEqualTo(paymentReference);
        assertThat(jdbcTemplate.queryForObject(
                "select upgrade_now from orders where id = ?",
                Boolean.class,
                orderId)).isTrue();

        MvcResult thirdResult = mockMvc.perform(post("/api/student/checkout/plans/PRO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "upgradeNow": false }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(orderId))
                .andExpect(jsonPath("$.upgradeNow").value(false))
                .andExpect(jsonPath("$.finalAmountVnd").value(amountVnd))
                .andReturn();
        JsonNode thirdBody = objectMapper.readTree(thirdResult.getResponse().getContentAsString());
        assertThat(thirdBody.get("paymentReference").isNull() ? null : thirdBody.get("paymentReference").asText())
                .isEqualTo(paymentReference);
        assertThat(jdbcTemplate.queryForObject(
                "select upgrade_now from orders where id = ?",
                Boolean.class,
                orderId)).isFalse();
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from orders where status = 'PENDING_PAYMENT'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void upgradeNowRejectedWhenAnotherUpcomingPlanExists() throws Exception {
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken(student.getEmail());
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        saveSubscription(student, PlanCode.VIP, now.minus(1, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));
        saveSubscription(student, PlanCode.PRO_PLUS, now.plus(10, ChronoUnit.DAYS), now.plus(40, ChronoUnit.DAYS));

        mockMvc.perform(post("/api/student/checkout/plans/PRO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "upgradeNow": true }
                                """))
                .andExpect(status().isBadRequest());

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from orders where status = 'PENDING_PAYMENT'",
                Integer.class)).isZero();
    }

    @Test
    void upgradeNowCancelsPurchasedVipAtSettlement() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        String studentToken = loginAndGetAccessToken(student.getEmail());
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant vipEndsAt = now.plus(10, ChronoUnit.DAYS);
        Subscription vip = saveSubscription(student, PlanCode.VIP, now.minus(1, ChronoUnit.DAYS), vipEndsAt);

        MvcResult checkoutResult = mockMvc.perform(post("/api/student/checkout/plans/PRO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "upgradeNow": true }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(checkoutResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/admin/orders/%d/mark-paid".formatted(orderId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        Instant paidAt = paidAtFor(orderId);
        Subscription purchasedPro = subscriptionForOrder(student, PlanCode.PRO, orderId);
        assertThat(purchasedPro.getSource()).isEqualTo(SubscriptionSource.PURCHASE);
        assertThat(purchasedPro.getStartsAt()).isEqualTo(paidAt);
        assertThat(purchasedPro.getEndsAt()).isEqualTo(paidAt.plus(30, ChronoUnit.DAYS));
        assertThat(purchasedPro.getOriginalStartsAt()).isEqualTo(vipEndsAt);
        assertThat(purchasedPro.getOriginalEndsAt()).isEqualTo(vipEndsAt.plus(30, ChronoUnit.DAYS));
        assertThat(purchasedPro.getActivatedEarlyAt()).isEqualTo(paidAt);
        assertThat(purchasedPro.getActivatedEarlyBy().getId()).isEqualTo(student.getId());

        assertThat(jdbcTemplate.queryForObject(
                "select status from subscriptions where id = ?",
                String.class,
                vip.getId())).isEqualTo("CANCELLED");
        assertThat(jdbcTemplate.queryForObject(
                "select cancelled_by from subscriptions where id = ?",
                Long.class,
                vip.getId())).isEqualTo(student.getId());
        assertThat(jdbcTemplate.queryForObject(
                "select cancelled_at from subscriptions where id = ?",
                java.time.OffsetDateTime.class,
                vip.getId()).toInstant()).isEqualTo(paidAt);
        assertThat(jdbcTemplate.queryForObject(
                "select cancel_reason from subscriptions where id = ?",
                String.class,
                vip.getId())).isEqualTo("Upgraded to PRO immediately.");
    }

    @Test
    void upgradeNowFallsBackWhenTimelineChanged() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        String studentToken = loginAndGetAccessToken(student.getEmail());
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant vipEndsAt = now.plus(10, ChronoUnit.DAYS);
        Subscription vip = saveSubscription(student, PlanCode.VIP, now.minus(1, ChronoUnit.DAYS), vipEndsAt);

        MvcResult checkoutResult = mockMvc.perform(post("/api/student/checkout/plans/PRO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "upgradeNow": true }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(checkoutResult.getResponse().getContentAsString()).get("id").asLong();

        Subscription extraUpcoming = saveSubscription(
                student,
                PlanCode.PRO_PLUS,
                vipEndsAt,
                vipEndsAt.plus(30, ChronoUnit.DAYS));

        mockMvc.perform(post("/api/admin/orders/%d/mark-paid".formatted(orderId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        Subscription purchasedPro = subscriptionForOrder(student, PlanCode.PRO, orderId);
        assertThat(purchasedPro.getSource()).isEqualTo(SubscriptionSource.PURCHASE);
        assertThat(purchasedPro.getStartsAt()).isEqualTo(extraUpcoming.getEndsAt());
        assertThat(purchasedPro.getEndsAt()).isEqualTo(extraUpcoming.getEndsAt().plus(30, ChronoUnit.DAYS));
        assertThat(purchasedPro.getOriginalStartsAt()).isNull();
        assertThat(purchasedPro.getOriginalEndsAt()).isNull();
        assertThat(purchasedPro.getActivatedEarlyAt()).isNull();

        Subscription unchangedVip = subscriptionRepository.findById(vip.getId()).orElseThrow();
        assertThat(unchangedVip.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(unchangedVip.getEndsAt()).isEqualTo(vipEndsAt);
    }

    @Test
    void studentSummaryExposesActiveUpcomingAndUpgradeOffer() throws Exception {
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken(student.getEmail());
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant vipEndsAt = now.plus(10, ChronoUnit.DAYS);
        Subscription vip = saveSubscription(student, PlanCode.VIP, now.minus(1, ChronoUnit.DAYS), vipEndsAt);
        Subscription queuedPro = saveSubscription(
                student,
                PlanCode.PRO,
                vipEndsAt,
                vipEndsAt.plus(30, ChronoUnit.DAYS));

        MvcResult result = mockMvc.perform(get("/api/student/subscription")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.planCode").value("VIP"))
                .andExpect(jsonPath("$.activePlans", hasSize(1)))
                .andExpect(jsonPath("$.activePlans[0].planCode").value("VIP"))
                .andExpect(jsonPath("$.upcomingPlans", hasSize(1)))
                .andExpect(jsonPath("$.upcomingPlans[0].planCode").value("PRO"))
                .andExpect(jsonPath("$.canUpgradeVipToProOnCheckout").value(false))
                .andExpect(jsonPath("$.upgradeOffer.subscriptionId").value(queuedPro.getId()))
                .andExpect(jsonPath("$.upgradeOffer.targetPlanCode").value("PRO"))
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());

        assertThat(Instant.parse(body.get("activePlans").get(0).get("startsAt").asText()))
                .isEqualTo(vip.getStartsAt());
        assertThat(Instant.parse(body.get("activePlans").get(0).get("endsAt").asText()))
                .isEqualTo(vipEndsAt);
        assertThat(Instant.parse(body.get("upcomingPlans").get(0).get("startsAt").asText()))
                .isEqualTo(queuedPro.getStartsAt());
        assertThat(Instant.parse(body.get("upcomingPlans").get(0).get("endsAt").asText()))
                .isEqualTo(queuedPro.getEndsAt());
        assertThat(Instant.parse(body.get("timelineEnd").asText())).isEqualTo(queuedPro.getEndsAt());

        JsonNode offer = body.get("upgradeOffer");
        assertThat(offer.get("subscriptionId").asLong()).isEqualTo(queuedPro.getId());
        assertThat(offer.get("targetPlanCode").asText()).isEqualTo("PRO");
        assertThat(Instant.parse(offer.get("targetStartsAt").asText())).isEqualTo(queuedPro.getStartsAt());
        assertThat(Instant.parse(offer.get("targetEndsAt").asText())).isEqualTo(queuedPro.getEndsAt());
        assertThat(Instant.parse(offer.get("currentPlanEndsAt").asText())).isEqualTo(vipEndsAt);
        Instant newStartsAt = Instant.parse(offer.get("newStartsAt").asText());
        Instant newEndsAt = Instant.parse(offer.get("newEndsAt").asText());
        assertThat(newEndsAt).isEqualTo(newStartsAt.plus(30, ChronoUnit.DAYS));
    }

    @Test
    void studentSummaryOffersCheckoutUpgradeForPurchasedVipOnly() throws Exception {
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken(student.getEmail());
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant vipEndsAt = now.plus(10, ChronoUnit.DAYS);
        saveSubscription(student, PlanCode.VIP, now.minus(1, ChronoUnit.DAYS), vipEndsAt);

        mockMvc.perform(get("/api/student/subscription")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canUpgradeVipToProOnCheckout").value(true))
                .andExpect(jsonPath("$.upgradeOffer").value(nullValue()))
                .andExpect(jsonPath("$.activePlans", hasSize(1)))
                .andExpect(jsonPath("$.activePlans[0].planCode").value("VIP"))
                .andExpect(jsonPath("$.upcomingPlans", hasSize(0)))
                .andExpect(jsonPath("$.timelineEnd").value(vipEndsAt.toString()));

        User grantedStudent = saveUser("granted-student@example.com", UserRole.STUDENT);
        String grantedStudentToken = loginAndGetAccessToken(grantedStudent.getEmail());
        Subscription grantedVip = saveSubscription(
                grantedStudent,
                PlanCode.VIP,
                now.minus(1, ChronoUnit.DAYS),
                vipEndsAt);
        grantedVip.setSource(SubscriptionSource.ADMIN_GRANT);
        grantedVip.setOrder(null);
        subscriptionRepository.saveAndFlush(grantedVip);

        mockMvc.perform(get("/api/student/subscription")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + grantedStudentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canUpgradeVipToProOnCheckout").value(false))
                .andExpect(jsonPath("$.upgradeOffer").value(nullValue()));
    }

    @Nested
    @NestedTestConfiguration(NestedTestConfiguration.EnclosingConfiguration.OVERRIDE)
    @ActiveProfiles("test")
    @AutoConfigureMockMvc
    @SpringBootTest(properties = {
            "app.monetization.plans.vip-price-vnd=200000",
            "app.monetization.plans.pro-price-vnd=500000",
            "app.monetization.plans.pro-plus-price-vnd=350000",
            "app.payments.sepay.enabled=true",
            "app.payments.sepay.bank-code=Vietcombank",
            "app.payments.sepay.bank-name=Vietcombank",
            "app.payments.sepay.account-number=0010000000355",
            "app.payments.sepay.account-name=CONG TY LEARNE"
    })
    class SepayEnabledPlanCheckoutTests {
        @Test
        void planCheckoutIncludesSepayPaymentInstructions() throws Exception {
            User student = saveUser("sepay-student@example.com", UserRole.STUDENT);
            String studentToken = loginAndGetAccessToken(student.getEmail());

            mockMvc.perform(post("/api/student/checkout/plans/VIP")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.paymentProvider").value("SEPAY"))
                    .andExpect(jsonPath("$.paymentReference").isNotEmpty())
                    .andExpect(jsonPath("$.paymentInstructions.qrUrl").value(containsString("https://vietqr.app/img?")))
                    .andExpect(jsonPath("$.paymentInstructions.amountVnd").value(200000));
        }
    }

    private Order savePendingProPlusOrder(User student, Long couponId) {
        long discountAmountVnd = couponId == null ? 0L : 70000L;
        Order order = new Order();
        order.setUser(student);
        order.setOrderType(OrderType.PLAN_SUBSCRIPTION);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setOriginalAmountVnd(350000L);
        order.setDiscountAmountVnd(discountAmountVnd);
        order.setFinalAmountVnd(350000L - discountAmountVnd);
        order.setCouponId(couponId);
        order.setPaymentProvider(PaymentProvider.INTERNAL);
        order.setExpiresAt(Instant.now().plusSeconds(900));

        OrderItem item = new OrderItem();
        item.setProductType(OrderItemProductType.PLAN);
        item.setPlanCode(PlanCode.PRO_PLUS);
        item.setItemNameSnapshot("PRO_PLUS Plan");
        item.setUnitAmountVnd(350000L);
        item.setQuantity(1);
        item.setTotalAmountVnd(350000L);
        order.addItem(item);

        return orderRepository.save(order);
    }

    private Order savePaidPlanOrder(User student, PlanCode planCode) {
        Order order = new Order();
        order.setUser(student);
        order.setOrderType(OrderType.PLAN_SUBSCRIPTION);
        order.setStatus(OrderStatus.PAID);
        order.setOriginalAmountVnd(500000L);
        order.setDiscountAmountVnd(0L);
        order.setFinalAmountVnd(500000L);
        order.setPaymentProvider(PaymentProvider.INTERNAL);
        order.setPaidAt(Instant.now());
        order.setExpiresAt(Instant.now().plusSeconds(900));

        OrderItem item = new OrderItem();
        item.setProductType(OrderItemProductType.PLAN);
        item.setPlanCode(planCode);
        item.setItemNameSnapshot(planCode.name());
        item.setUnitAmountVnd(500000L);
        item.setQuantity(1);
        item.setTotalAmountVnd(500000L);
        order.addItem(item);

        return orderRepository.save(order);
    }

    private Subscription saveSubscription(User student, PlanCode planCode, Instant startsAt, Instant endsAt) {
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

    private Subscription subscriptionForOrder(User student, PlanCode planCode, long orderId) {
        return subscriptionRepository.findByUserOrderByStartsAtDescIdDesc(student).stream()
                .filter(subscription -> subscription.getPlanCode() == planCode)
                .filter(subscription -> subscription.getOrder() != null
                        && subscription.getOrder().getId().equals(orderId))
                .findFirst()
                .orElseThrow();
    }

    private JsonNode previewPlan(long studentId, String adminToken, PlanCode planCode) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/students/{userId}/subscriptions/preview", studentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "planCode": "%s" }
                                """.formatted(planCode)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode assignPlan(long studentId, String adminToken, String body) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/students/{userId}/subscriptions", studentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private long createCoupon(String adminToken, String requestBody) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/coupons")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private String planCouponRequest(String code) {
        return couponRequest(code, "VIP");
    }

    private String couponRequest(String code, String productScope) {
        Instant now = Instant.now();
        return """
                {
                  "code": "%s",
                  "discountType": "PERCENT",
                  "discountValue": 20,
                  "minOrderAmountVnd": 100000,
                  "maxDiscountAmountVnd": null,
                  "minimumFinalAmountVnd": 10000,
                  "usageLimitTotal": 100,
                  "usageLimitPerUser": 1,
                  "validFrom": "%s",
                  "validUntil": "%s",
                  "productScopes": ["%s"],
                  "courseIds": [],
                  "teacherIds": []
                }
                """.formatted(code, now.minusSeconds(86_400), now.plusSeconds(86_400), productScope);
    }

    private Instant paidAtFor(long orderId) {
        return jdbcTemplate.queryForObject(
                "select paid_at from orders where id = ?",
                java.time.OffsetDateTime.class,
                orderId).toInstant();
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
