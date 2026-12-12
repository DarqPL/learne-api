package com.learne.backend.monetization;

import static org.assertj.core.api.Assertions.assertThat;

import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.monetization.entity.Order;
import com.learne.backend.monetization.entity.PlanCatalog;
import com.learne.backend.monetization.entity.PlanPriceHistory;
import com.learne.backend.monetization.entity.Subscription;
import com.learne.backend.monetization.enums.OrderStatus;
import com.learne.backend.monetization.enums.OrderType;
import com.learne.backend.monetization.enums.PaymentProvider;
import com.learne.backend.monetization.enums.PlanCode;
import com.learne.backend.monetization.enums.SubscriptionSource;
import com.learne.backend.monetization.enums.SubscriptionStatus;
import com.learne.backend.monetization.repository.OrderRepository;
import com.learne.backend.monetization.repository.PlanCatalogRepository;
import com.learne.backend.monetization.repository.PlanPriceHistoryRepository;
import com.learne.backend.monetization.repository.SubscriptionRepository;
import com.learne.backend.testsupport.TestDatabaseCleaner;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@SpringBootTest
class PlanEntityMappingTests {
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PlanCatalogRepository planCatalogRepository;

    @Autowired
    private PlanPriceHistoryRepository planPriceHistoryRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        TestDatabaseCleaner.clean(jdbcTemplate);
    }

    @Test
    void planCatalogPriceHistoryAndSubscriptionSourcesPersist() {
        String suffix = UUID.randomUUID().toString();
        User admin = userRepository.save(user("plan-admin-" + suffix + "@example.com", UserRole.ADMIN));
        User student = userRepository.save(user("plan-student-" + suffix + "@example.com", UserRole.STUDENT));
        Instant now = Instant.now();

        PlanCatalog catalog = new PlanCatalog();
        catalog.setPlanCode(PlanCode.VIP);
        catalog.setPriceVnd(200_000L);
        catalog.setUpdatedBy(admin);
        catalog = planCatalogRepository.saveAndFlush(catalog);

        assertThat(catalog.getCreatedAt()).isNotNull();
        assertThat(catalog.getUpdatedAt()).isNotNull();
        assertThat(planCatalogRepository.findById(PlanCode.VIP)).isPresent();

        PlanPriceHistory history = new PlanPriceHistory();
        history.setPlanCode(PlanCode.VIP);
        history.setOldPriceVnd(200_000L);
        history.setNewPriceVnd(250_000L);
        history.setReason("Seasonal price adjustment");
        history.setChangedBy(admin);
        history = planPriceHistoryRepository.saveAndFlush(history);

        assertThat(history.getId()).isNotNull();
        assertThat(history.getChangedAt()).isNotNull();
        assertThat(planPriceHistoryRepository.findTop50ByPlanCodeOrderByChangedAtDesc(PlanCode.VIP))
                .extracting(PlanPriceHistory::getId)
                .containsExactly(history.getId());

        Order order = new Order();
        order.setUser(student);
        order.setOrderType(OrderType.COURSE_PURCHASE);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setOriginalAmountVnd(300_000L);
        order.setFinalAmountVnd(300_000L);
        order.setPaymentProvider(PaymentProvider.INTERNAL);
        order.setExpiresAt(now.plus(1, ChronoUnit.HOURS));
        order = orderRepository.saveAndFlush(order);

        assertThat(order.isUpgradeNow()).isFalse();
        assertThat(jdbcTemplate.queryForObject(
                "select upgrade_now from orders where id = ?", Boolean.class, order.getId()))
                .isFalse();

        Subscription purchase = new Subscription();
        purchase.setUser(student);
        purchase.setPlanCode(PlanCode.VIP);
        purchase.setStatus(SubscriptionStatus.ACTIVE);
        purchase.setStartsAt(now);
        purchase.setEndsAt(now.plus(30, ChronoUnit.DAYS));
        purchase.setOrder(order);
        purchase.setSource(SubscriptionSource.PURCHASE);
        purchase = subscriptionRepository.saveAndFlush(purchase);

        assertThat(purchase.getOrder()).isNotNull();
        assertThat(purchase.getOrder().getId()).isEqualTo(order.getId());
        assertThat(purchase.getSource()).isEqualTo(SubscriptionSource.PURCHASE);

        Subscription grant = new Subscription();
        grant.setUser(student);
        grant.setPlanCode(PlanCode.PRO);
        grant.setStatus(SubscriptionStatus.ACTIVE);
        grant.setStartsAt(now.plus(30, ChronoUnit.DAYS));
        grant.setEndsAt(now.plus(60, ChronoUnit.DAYS));
        grant.setOrder(null);
        grant.setSource(SubscriptionSource.ADMIN_GRANT);
        grant.setGrantedBy(admin);
        grant.setGrantReason("Promotional grant");
        grant = subscriptionRepository.saveAndFlush(grant);

        assertThat(grant.getId()).isNotNull();
        assertThat(grant.getOrder()).isNull();
        assertThat(grant.getSource()).isEqualTo(SubscriptionSource.ADMIN_GRANT);
        assertThat(grant.getGrantedBy()).isNotNull();
        assertThat(grant.getGrantedBy().getId()).isEqualTo(admin.getId());
        assertThat(grant.getGrantReason()).isEqualTo("Promotional grant");
    }

    private User user(String email, UserRole role) {
        User user = new User();
        user.setEmail(email);
        user.setFullName("Plan Mapping User");
        user.setPasswordHash("hash");
        user.setRole(role);
        user.setActive(true);
        user.setLocked(false);
        user.setMustChangePassword(false);
        return user;
    }
}
