package com.learne.backend.monetization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.monetization.dto.AdminPlanAssignmentPreviewRequest;
import com.learne.backend.monetization.dto.AdminPlanAssignmentRequest;
import com.learne.backend.monetization.dto.AdminPlanAssignmentPreviewResponse;
import com.learne.backend.monetization.dto.VipCourseSelectionResponse;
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
import com.learne.backend.monetization.repository.VipCourseSelectionRepository;
import com.learne.backend.monetization.service.AdminSubscriptionService;
import com.learne.backend.monetization.service.VipSelectionService;
import com.learne.backend.teacher.content.entity.Course;
import com.learne.backend.teacher.content.enums.ContentStatus;
import com.learne.backend.teacher.content.enums.CoursePriceStatus;
import com.learne.backend.teacher.content.enums.CoursePricingType;
import com.learne.backend.teacher.content.enums.CourseType;
import com.learne.backend.teacher.content.repository.CourseRepository;
import com.learne.backend.testsupport.SubmissionHttpPostgresSupport;
import com.learne.backend.testsupport.TestDatabaseCleaner;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Postgres-backed regression coverage for the student-row lock shared by VIP selection mutations
 * and plan writers (Admin assignment, settlement, early upgrade).
 */
@ActiveProfiles("test")
@SpringBootTest
class VipSelectionConcurrencyTests extends SubmissionHttpPostgresSupport {
    @Autowired private UserRepository userRepository;
    @Autowired private SubscriptionRepository subscriptionRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private VipCourseSelectionRepository vipCourseSelectionRepository;
    @Autowired private VipSelectionService vipSelectionService;
    @Autowired private AdminSubscriptionService adminSubscriptionService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private CacheManager cacheManager;
    @Autowired private PlatformTransactionManager transactionManager;

    private ExecutorService executor;

    @BeforeEach
    void setUp() {
        TestDatabaseCleaner.clean(jdbcTemplate, cacheManager);
        executor = Executors.newFixedThreadPool(3);
    }

    @AfterEach
    void tearDown() {
        executor.shutdownNow();
    }

    @Test
    void selectionMutationWaitsForTheStudentRowLock() throws Exception {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        User student = saveUser("lock-student@example.com", UserRole.STUDENT);
        Subscription activeVip = saveActiveVip(student, now.minusSeconds(60), now.plusSeconds(3600));
        Course course = savePaidCourse("English A2 Premium", "A2");
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);

        CountDownLatch lockHeld = new CountDownLatch(1);
        CountDownLatch releaseLock = new CountDownLatch(1);
        Future<?> lockHolder = executor.submit(() -> transactionTemplate.executeWithoutResult(status -> {
            userRepository.findByIdForUpdate(student.getId()).orElseThrow();
            lockHeld.countDown();
            await(releaseLock);
        }));
        assertThat(lockHeld.await(10, TimeUnit.SECONDS)).isTrue();

        CountDownLatch selectionStarted = new CountDownLatch(1);
        Future<VipCourseSelectionResponse> selectionFuture = executor.submit(() -> {
            selectionStarted.countDown();
            return vipSelectionService.select(student, course.getId());
        });
        assertThat(selectionStarted.await(10, TimeUnit.SECONDS)).isTrue();
        try {
            // Without the student lock the mutation commits while the writer transaction holds the row.
            assertThatThrownBy(() -> selectionFuture.get(750, TimeUnit.MILLISECONDS))
                    .isInstanceOf(TimeoutException.class);
        } finally {
            releaseLock.countDown();
        }

        assertThat(selectionFuture.get(10, TimeUnit.SECONDS)).isNotNull();
        lockHolder.get(10, TimeUnit.SECONDS);
        assertThat(activeCourseIds(activeVip)).containsExactly(course.getId());
    }

    @Test
    void selectionRacingContiguousAdminAssignmentKeepsInvariants() throws Exception {
        User admin = saveUser("race-admin@example.com", UserRole.ADMIN);
        Course course = savePaidCourse("English A2 Premium", "A2");

        for (int iteration = 0; iteration < 5; iteration++) {
            Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
            User student = saveUser("race-student-" + iteration + "@example.com", UserRole.STUDENT);
            Subscription activeVip = saveActiveVip(student, now.minusSeconds(60), now.plusSeconds(3600));
            AdminPlanAssignmentPreviewResponse preview = adminSubscriptionService.preview(
                    student.getId(), new AdminPlanAssignmentPreviewRequest(PlanCode.VIP, 30));
            assertThat(preview.timelineToken()).isNotBlank();

            CyclicBarrier barrier = new CyclicBarrier(2);
            Future<VipCourseSelectionResponse> selectionFuture = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return vipSelectionService.select(student, course.getId());
            });
            Future<?> assignmentFuture = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return adminSubscriptionService.assign(
                        student.getId(),
                        new AdminPlanAssignmentRequest(
                                PlanCode.VIP, 30, "Concurrent contiguous grant", preview.timelineToken()),
                        admin);
            });

            awaitSuccessful(selectionFuture);
            awaitSuccessful(assignmentFuture);

            List<Subscription> subscriptions = subscriptionRepository.findByUserOrderByStartsAtDescIdDesc(student);
            assertThat(subscriptions).hasSize(2);
            Subscription futureVip = subscriptions.stream()
                    .filter(subscription -> subscription.getSource() == SubscriptionSource.ADMIN_GRANT)
                    .findFirst()
                    .orElseThrow();
            assertThat(futureVip.getStartsAt()).isEqualTo(activeVip.getEndsAt());
            assertThat(activeCourseIds(futureVip)).containsExactly(course.getId());

            Subscription unchangedVip = subscriptionRepository.findById(activeVip.getId()).orElseThrow();
            assertThat(unchangedVip.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
            assertThat(unchangedVip.getStartsAt()).isEqualTo(activeVip.getStartsAt());
            assertThat(unchangedVip.getEndsAt()).isEqualTo(activeVip.getEndsAt());
            assertThat(activeCourseIds(unchangedVip)).containsExactly(course.getId());
        }
    }

    private <T> T awaitSuccessful(Future<T> future) throws Exception {
        try {
            return future.get(20, TimeUnit.SECONDS);
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof Exception nested) {
                throw nested;
            }
            throw exception;
        }
    }

    private void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for the test latch.");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for the test latch.", exception);
        }
    }

    private List<Long> activeCourseIds(Subscription subscription) {
        return vipCourseSelectionRepository.findBySubscriptionAndReplacedAtIsNullOrderBySelectedAtAsc(subscription)
                .stream()
                .map(selection -> selection.getCourse().getId())
                .toList();
    }

    private Subscription saveActiveVip(User student, Instant startsAt, Instant endsAt) {
        Subscription subscription = new Subscription();
        subscription.setUser(student);
        subscription.setPlanCode(PlanCode.VIP);
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setSource(SubscriptionSource.PURCHASE);
        subscription.setStartsAt(startsAt);
        subscription.setEndsAt(endsAt);
        subscription.setOrder(savePaidPlanOrder(student, PlanCode.VIP));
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

    private Course savePaidCourse(String name, String level) {
        User teacher = saveUser("race-teacher@example.com", UserRole.TEACHER);
        Course course = new Course();
        course.setTeacher(teacher);
        course.setName(name);
        course.setDescription("Premium English course");
        course.setType(CourseType.COMPREHENSIVE);
        course.setLevel(level);
        course.setOrderIndex(1);
        course.setStatus(ContentStatus.APPROVED);
        course.setPricingType(CoursePricingType.PAID);
        course.setPriceAmountVnd(300_000L);
        course.setProposedPriceAmountVnd(300_000L);
        course.setPriceStatus(CoursePriceStatus.APPROVED);
        return courseRepository.save(course);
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
}
