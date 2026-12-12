package com.learne.backend.monetization;

import static org.assertj.core.api.Assertions.assertThat;

import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.monetization.dto.VipCourseSelectionResponse;
import com.learne.backend.monetization.entity.Order;
import com.learne.backend.monetization.entity.OrderItem;
import com.learne.backend.monetization.entity.Subscription;
import com.learne.backend.monetization.entity.VipCourseSelection;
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
import com.learne.backend.monetization.service.CourseAccessService;
import com.learne.backend.monetization.service.VipSelectionService;
import com.learne.backend.student.learning.enums.CourseAccessStatus;
import com.learne.backend.teacher.content.entity.Course;
import com.learne.backend.teacher.content.enums.ContentStatus;
import com.learne.backend.teacher.content.enums.CoursePriceStatus;
import com.learne.backend.teacher.content.enums.CoursePricingType;
import com.learne.backend.teacher.content.enums.CourseType;
import com.learne.backend.teacher.content.repository.CourseRepository;
import com.learne.backend.testsupport.TestDatabaseCleaner;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@SpringBootTest
class VipSelectionCarryOverTests {
    @Autowired private UserRepository userRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private SubscriptionRepository subscriptionRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private VipCourseSelectionRepository vipCourseSelectionRepository;
    @Autowired private VipSelectionService vipSelectionService;
    @Autowired private CourseAccessService courseAccessService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private CacheManager cacheManager;

    private Instant now;
    private User student;
    private User teacher;

    @BeforeEach
    void setUp() {
        TestDatabaseCleaner.clean(jdbcTemplate, cacheManager);
        now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        student = saveUser("student@example.com", UserRole.STUDENT);
        teacher = saveUser("teacher@example.com", UserRole.TEACHER);
    }

    @Test
    void contiguousNewWindowInheritsActiveSelections() {
        Subscription activeVip = saveVip(SubscriptionSource.PURCHASE,
                now.minusSeconds(60), now.plusSeconds(3600));
        Course course = savePaidCourse("English A2 Premium", "A2");
        vipSelectionService.select(student, course.getId());

        Subscription grantedVip = saveVip(SubscriptionSource.ADMIN_GRANT,
                activeVip.getEndsAt(), activeVip.getEndsAt().plusSeconds(3600));
        vipSelectionService.initializeSelectionsForNewWindow(student, grantedVip);

        List<VipCourseSelection> inherited =
                vipCourseSelectionRepository.findBySubscriptionAndReplacedAtIsNullOrderBySelectedAtAsc(grantedVip);
        assertThat(inherited).hasSize(1);
        assertThat(inherited.getFirst().getCourse().getId()).isEqualTo(course.getId());
        assertThat(inherited.getFirst().getLevel()).isEqualTo("A2");
        assertThat(inherited.getFirst().getSubscription().getId()).isEqualTo(grantedVip.getId());
    }

    @Test
    void changesToActiveSelectionPropagateToContiguousFutureWindow() {
        Subscription activeVip = saveVip(SubscriptionSource.PURCHASE,
                now.minusSeconds(60), now.plusSeconds(3600));
        Course first = savePaidCourse("English A2 One", "A2");
        Course second = savePaidCourse("English A2 Two", "A2");
        VipCourseSelectionResponse firstSelection = vipSelectionService.select(student, first.getId());

        Subscription futureVip = saveVip(SubscriptionSource.ADMIN_GRANT,
                activeVip.getEndsAt(), activeVip.getEndsAt().plusSeconds(3600));
        vipSelectionService.initializeSelectionsForNewWindow(student, futureVip);

        VipCourseSelectionResponse secondSelection = vipSelectionService.select(student, second.getId());
        assertThat(activeCourseIds(futureVip))
                .containsExactlyInAnyOrder(first.getId(), second.getId());

        vipSelectionService.remove(student, secondSelection.id());
        assertThat(activeCourseIds(futureVip)).containsExactly(first.getId());

        vipSelectionService.remove(student, firstSelection.id());
        assertThat(activeCourseIds(futureVip)).isEmpty();

        vipSelectionService.select(student, first.getId());
        List<VipCourseSelection> rowsForFirst = allSelections(futureVip).stream()
                .filter(selection -> selection.getCourse().getId().equals(first.getId()))
                .toList();
        assertThat(rowsForFirst).hasSize(1);
        assertThat(rowsForFirst.getFirst().getReplacedAt()).isNull();
        assertThat(activeCourseIds(futureVip)).containsExactly(first.getId());
    }

    @Test
    void replacingSelectionUpdatesContiguousFutureWindow() {
        Subscription activeVip = saveVip(SubscriptionSource.PURCHASE,
                now.minusSeconds(60), now.plusSeconds(3600));
        Course first = savePaidCourse("English A2 One", "A2");
        Course second = savePaidCourse("English A2 Two", "A2");
        Course replacement = savePaidCourse("English A2 Replacement", "A2");
        vipSelectionService.select(student, first.getId());
        vipSelectionService.select(student, second.getId());

        Subscription futureVip = saveVip(SubscriptionSource.ADMIN_GRANT,
                activeVip.getEndsAt(), activeVip.getEndsAt().plusSeconds(3600));
        vipSelectionService.initializeSelectionsForNewWindow(student, futureVip);

        VipCourseSelection firstSelection = activeSelections(activeVip).stream()
                .filter(selection -> selection.getCourse().getId().equals(first.getId()))
                .findFirst()
                .orElseThrow();
        vipSelectionService.select(student, replacement.getId(), firstSelection.getId());

        assertThat(activeCourseIds(futureVip))
                .containsExactlyInAnyOrder(second.getId(), replacement.getId());
        Optional<VipCourseSelection> replacedInFuture = allSelections(futureVip).stream()
                .filter(selection -> selection.getCourse().getId().equals(first.getId()))
                .findFirst();
        assertThat(replacedInFuture).isPresent();
        assertThat(replacedInFuture.orElseThrow().getReplacedAt()).isNotNull();
    }

    @Test
    void vipWindowSeparatedByAnotherPlanInheritsNothing() {
        Subscription activeVip = saveVip(SubscriptionSource.PURCHASE,
                now.minusSeconds(60), now.plusSeconds(3600));
        Course course = savePaidCourse("English A2 Premium", "A2");
        vipSelectionService.select(student, course.getId());

        Instant proStart = activeVip.getEndsAt();
        Instant proEnd = proStart.plusSeconds(3600);
        saveSubscription(PlanCode.PRO, SubscriptionSource.PURCHASE, proStart, proEnd);
        Subscription futureVip = saveVip(SubscriptionSource.ADMIN_GRANT,
                proEnd, proEnd.plusSeconds(3600));

        vipSelectionService.initializeSelectionsForNewWindow(student, futureVip);
        vipSelectionService.syncContiguousSuccessors(student, activeVip);

        assertThat(activeCourseIds(futureVip)).isEmpty();
        assertThat(activeCourseIds(activeVip)).containsExactly(course.getId());
    }

    @Test
    void chainedContiguousWindowsReceiveSelections() {
        Subscription activeVip = saveVip(SubscriptionSource.PURCHASE,
                now.minusSeconds(60), now.plusSeconds(3600));
        Course first = savePaidCourse("English A2 One", "A2");
        Course second = savePaidCourse("English A2 Two", "A2");
        vipSelectionService.select(student, first.getId());

        Subscription middleVip = saveVip(SubscriptionSource.ADMIN_GRANT,
                activeVip.getEndsAt(), activeVip.getEndsAt().plusSeconds(3600));
        Subscription lastVip = saveVip(SubscriptionSource.ADMIN_GRANT,
                middleVip.getEndsAt(), middleVip.getEndsAt().plusSeconds(3600));
        vipSelectionService.initializeSelectionsForNewWindow(student, middleVip);

        vipSelectionService.select(student, second.getId());

        assertThat(activeCourseIds(middleVip))
                .containsExactlyInAnyOrder(first.getId(), second.getId());
        assertThat(activeCourseIds(lastVip))
                .containsExactlyInAnyOrder(first.getId(), second.getId());
    }

    @Test
    void initializingEarlierWindowCascadesSelectionsToLaterWindow() {
        Subscription activeVip = saveVip(SubscriptionSource.PURCHASE,
                now.minusSeconds(60), now.plusSeconds(3600));
        Course course = savePaidCourse("English A2 Premium", "A2");
        vipSelectionService.select(student, course.getId());

        Instant middleStart = activeVip.getEndsAt();
        Instant middleEnd = middleStart.plusSeconds(3600);
        Subscription lastVip = saveVip(SubscriptionSource.ADMIN_GRANT,
                middleEnd, middleEnd.plusSeconds(3600));
        Subscription middleVip = saveVip(SubscriptionSource.ADMIN_GRANT, middleStart, middleEnd);

        vipSelectionService.initializeSelectionsForNewWindow(student, middleVip);

        assertThat(activeCourseIds(middleVip)).containsExactly(course.getId());
        assertThat(activeCourseIds(lastVip)).containsExactly(course.getId());
    }

    @Test
    void futureVipWindowDoesNotGrantCourseAccessBeforeItsStart() {
        Subscription predecessor = saveVip(SubscriptionSource.PURCHASE,
                now.minusSeconds(60), now.plusSeconds(3600));
        Course course = savePaidCourse("English A2 Premium", "A2");
        vipSelectionService.select(student, course.getId());

        Subscription futureVip = saveVip(SubscriptionSource.ADMIN_GRANT,
                predecessor.getEndsAt(), predecessor.getEndsAt().plusSeconds(3600));
        vipSelectionService.initializeSelectionsForNewWindow(student, futureVip);
        assertThat(activeCourseIds(futureVip)).containsExactly(course.getId());

        predecessor.setStatus(SubscriptionStatus.CANCELLED);
        subscriptionRepository.save(predecessor);
        assertThat(courseAccessService.accessStatus(student, course))
                .isEqualTo(CourseAccessStatus.LOCKED);

        futureVip.setStartsAt(now.minusSeconds(60));
        subscriptionRepository.save(futureVip);
        assertThat(courseAccessService.accessStatus(student, course))
                .isEqualTo(CourseAccessStatus.OWNED);
    }

    private List<Long> activeCourseIds(Subscription subscription) {
        return activeSelections(subscription).stream()
                .map(selection -> selection.getCourse().getId())
                .toList();
    }

    private List<VipCourseSelection> activeSelections(Subscription subscription) {
        return vipCourseSelectionRepository.findBySubscriptionAndReplacedAtIsNullOrderBySelectedAtAsc(subscription);
    }

    private List<VipCourseSelection> allSelections(Subscription subscription) {
        return vipCourseSelectionRepository.findAll().stream()
                .filter(selection -> selection.getSubscription().getId().equals(subscription.getId()))
                .toList();
    }

    private Subscription saveVip(SubscriptionSource source, Instant startsAt, Instant endsAt) {
        return saveSubscription(PlanCode.VIP, source, startsAt, endsAt);
    }

    private Subscription saveSubscription(PlanCode planCode, SubscriptionSource source,
                                          Instant startsAt, Instant endsAt) {
        Subscription subscription = new Subscription();
        subscription.setUser(student);
        subscription.setPlanCode(planCode);
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setSource(source);
        subscription.setStartsAt(startsAt);
        subscription.setEndsAt(endsAt);
        if (source == SubscriptionSource.PURCHASE) {
            subscription.setOrder(savePaidPlanOrder(planCode));
        } else {
            subscription.setGrantedBy(teacher);
            subscription.setGrantReason("Carry-over test grant");
        }
        return subscriptionRepository.save(subscription);
    }

    private Order savePaidPlanOrder(PlanCode planCode) {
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
