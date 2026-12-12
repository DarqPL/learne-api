package com.learne.backend.monetization;

import static org.assertj.core.api.Assertions.assertThat;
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
import com.learne.backend.monetization.service.PlanCatalogService;
import com.learne.backend.testsupport.TestDatabaseCleaner;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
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
class AdminPlanCatalogApiTests {
    @Autowired private UserRepository userRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private SubscriptionRepository subscriptionRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private CacheManager cacheManager;
    @Autowired private PlanCatalogSeeder planCatalogSeeder;
    @Autowired private PlanCatalogService planCatalogService;
    @Autowired private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        TestDatabaseCleaner.clean(jdbcTemplate, cacheManager);
        planCatalogSeeder.seed();
    }

    @Test
    void adminCanListCurrentPrices() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);

        mockMvc.perform(get("/api/admin/plans")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + loginAndGetAccessToken(admin.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].planCode").value("VIP"))
                .andExpect(jsonPath("$[0].name").value("VIP Plan"))
                .andExpect(jsonPath("$[0].priceVnd").value(234000))
                .andExpect(jsonPath("$[0].updatedAt").isNotEmpty())
                .andExpect(jsonPath("$[1].planCode").value("PRO"))
                .andExpect(jsonPath("$[1].name").value("PRO Plan"))
                .andExpect(jsonPath("$[1].priceVnd").value(534000))
                .andExpect(jsonPath("$[2].planCode").value("PRO_PLUS"))
                .andExpect(jsonPath("$[2].name").value("PRO_PLUS Plan"))
                .andExpect(jsonPath("$[2].priceVnd").value(384000));
    }

    @Test
    void adminPriceUpdateWritesHistoryAndEvictsCache() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        assertThat(vipPrice(planCatalogService.list())).isEqualTo(234_000L);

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
                .andExpect(jsonPath("$.planCode").value("VIP"))
                .andExpect(jsonPath("$.priceVnd").value(250000))
                .andExpect(jsonPath("$.updatedByName").value("ADMIN User"))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());

        Long storedPrice = jdbcTemplate.queryForObject(
                "select price_vnd from plan_catalog where plan_code = 'VIP'", Long.class);
        assertThat(storedPrice).isEqualTo(250_000L);

        List<Map<String, Object>> history = jdbcTemplate.queryForList(
                "select old_price_vnd, new_price_vnd, reason, changed_by "
                        + "from plan_price_history where plan_code = 'VIP'");
        assertThat(history).hasSize(1);
        assertThat(((Number) history.getFirst().get("old_price_vnd")).longValue()).isEqualTo(234_000L);
        assertThat(((Number) history.getFirst().get("new_price_vnd")).longValue()).isEqualTo(250_000L);
        assertThat(history.getFirst().get("reason")).isEqualTo("Quarterly price review");
        assertThat(((Number) history.getFirst().get("changed_by")).longValue()).isEqualTo(admin.getId());

        assertThat(vipPrice(planCatalogService.list())).isEqualTo(250_000L);
    }

    @Test
    void priceUpdateRejectsInvalidAndUnchangedValues() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        String adminToken = loginAndGetAccessToken(admin.getEmail());

        mockMvc.perform(put("/api/admin/plans/VIP")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(priceRequest(999L, "Below the minimum")))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/admin/plans/VIP")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(priceRequest(234_000L, "Same price request")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Price is unchanged."));

        mockMvc.perform(put("/api/admin/plans/VIP")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(priceRequest(250_000L, "   ")))
                .andExpect(status().isBadRequest());

        Long storedPrice = jdbcTemplate.queryForObject(
                "select price_vnd from plan_catalog where plan_code = 'VIP'", Long.class);
        Integer historyCount = jdbcTemplate.queryForObject(
                "select count(*) from plan_price_history", Integer.class);
        assertThat(storedPrice).isEqualTo(234_000L);
        assertThat(historyCount).isZero();
    }

    @Test
    void priceHistoryReturnsNewestFirst() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        String adminToken = loginAndGetAccessToken(admin.getEmail());

        updatePrice(adminToken, 250_000L, "First raise");
        updatePrice(adminToken, 275_000L, "Second raise");

        mockMvc.perform(get("/api/admin/plans/VIP/price-history")
                        .param("limit", "50")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].planCode").value("VIP"))
                .andExpect(jsonPath("$[0].oldPriceVnd").value(250000))
                .andExpect(jsonPath("$[0].newPriceVnd").value(275000))
                .andExpect(jsonPath("$[0].reason").value("Second raise"))
                .andExpect(jsonPath("$[0].changedByName").value("ADMIN User"))
                .andExpect(jsonPath("$[0].changedAt").isNotEmpty())
                .andExpect(jsonPath("$[1].oldPriceVnd").value(234000))
                .andExpect(jsonPath("$[1].newPriceVnd").value(250000))
                .andExpect(jsonPath("$[1].reason").value("First raise"));

        mockMvc.perform(get("/api/admin/plans/VIP/price-history")
                        .param("limit", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].reason").value("Second raise"));
    }

    @Test
    void priceChangeLeavesExistingOrdersAndSubscriptionTermsUntouched() throws Exception {
        User admin = saveUser("admin@example.com", UserRole.ADMIN);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String adminToken = loginAndGetAccessToken(admin.getEmail());

        Instant startsAt = Instant.now().truncatedTo(ChronoUnit.SECONDS).minusSeconds(60);
        Instant endsAt = startsAt.plus(30, ChronoUnit.DAYS);
        Order paidOrder = savePlanOrder(student, OrderStatus.PAID, 500_000L);
        Subscription subscription = saveSubscription(student, paidOrder, startsAt, endsAt);
        Order pendingOrder = savePlanOrder(student, OrderStatus.PENDING_PAYMENT, 650_000L);

        updatePrice(adminToken, 250_000L, "Price change with existing orders");

        Order paidAfter = orderRepository.findById(paidOrder.getId()).orElseThrow();
        assertThat(paidAfter.getOriginalAmountVnd()).isEqualTo(500_000L);
        assertThat(paidAfter.getDiscountAmountVnd()).isZero();
        assertThat(paidAfter.getFinalAmountVnd()).isEqualTo(500_000L);

        Order pendingAfter = orderRepository.findById(pendingOrder.getId()).orElseThrow();
        assertThat(pendingAfter.getFinalAmountVnd()).isEqualTo(650_000L);

        List<Map<String, Object>> paidItems = jdbcTemplate.queryForList(
                "select unit_amount_vnd, total_amount_vnd from order_items where order_id = ?",
                paidOrder.getId());
        assertThat(paidItems).hasSize(1);
        assertThat(((Number) paidItems.getFirst().get("unit_amount_vnd")).longValue()).isEqualTo(500_000L);
        assertThat(((Number) paidItems.getFirst().get("total_amount_vnd")).longValue()).isEqualTo(500_000L);

        List<Map<String, Object>> pendingItems = jdbcTemplate.queryForList(
                "select unit_amount_vnd, total_amount_vnd from order_items where order_id = ?",
                pendingOrder.getId());
        assertThat(pendingItems).hasSize(1);
        assertThat(((Number) pendingItems.getFirst().get("unit_amount_vnd")).longValue()).isEqualTo(650_000L);
        assertThat(((Number) pendingItems.getFirst().get("total_amount_vnd")).longValue()).isEqualTo(650_000L);

        Subscription subscriptionAfter = subscriptionRepository.findById(subscription.getId()).orElseThrow();
        assertThat(subscriptionAfter.getStartsAt()).isEqualTo(startsAt);
        assertThat(subscriptionAfter.getEndsAt()).isEqualTo(endsAt);
        assertThat(subscriptionAfter.getPlanCode()).isEqualTo(PlanCode.VIP);
        assertThat(subscriptionAfter.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
    }

    private Order savePlanOrder(User student, OrderStatus status, long amountVnd) {
        Order order = new Order();
        order.setUser(student);
        order.setOrderType(OrderType.PLAN_SUBSCRIPTION);
        order.setStatus(status);
        order.setOriginalAmountVnd(amountVnd);
        order.setDiscountAmountVnd(0L);
        order.setFinalAmountVnd(amountVnd);
        order.setPaymentProvider(PaymentProvider.INTERNAL);
        order.setExpiresAt(Instant.now().plusSeconds(900));
        if (status == OrderStatus.PAID) {
            order.setPaidAt(Instant.now());
        }

        OrderItem item = new OrderItem();
        item.setProductType(OrderItemProductType.PLAN);
        item.setPlanCode(PlanCode.VIP);
        item.setItemNameSnapshot(PlanCode.VIP.name());
        item.setUnitAmountVnd(amountVnd);
        item.setQuantity(1);
        item.setTotalAmountVnd(amountVnd);
        order.addItem(item);

        return orderRepository.save(order);
    }

    private Subscription saveSubscription(User student, Order order, Instant startsAt, Instant endsAt) {
        Subscription subscription = new Subscription();
        subscription.setUser(student);
        subscription.setPlanCode(PlanCode.VIP);
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setSource(SubscriptionSource.PURCHASE);
        subscription.setStartsAt(startsAt);
        subscription.setEndsAt(endsAt);
        subscription.setOrder(order);
        return subscriptionRepository.save(subscription);
    }

    private void updatePrice(String adminToken, long priceVnd, String reason) throws Exception {
        mockMvc.perform(put("/api/admin/plans/VIP")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(priceRequest(priceVnd, reason)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priceVnd").value(priceVnd));
    }

    private String priceRequest(long priceVnd, String reason) {
        return """
                {
                  "priceVnd": %d,
                  "reason": "%s"
                }
                """.formatted(priceVnd, reason);
    }

    private Long vipPrice(List<PlanCatalogService.PlanCatalogItem> items) {
        return items.stream()
                .filter(item -> item.planCode() == PlanCode.VIP)
                .map(PlanCatalogService.PlanCatalogItem::priceVnd)
                .findFirst()
                .orElseThrow();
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
