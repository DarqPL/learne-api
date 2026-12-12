package com.learne.backend.monetization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.learne.backend.domain.auth.User;
import com.learne.backend.monetization.entity.Subscription;
import com.learne.backend.monetization.enums.PlanCode;
import com.learne.backend.monetization.enums.SubscriptionSource;
import com.learne.backend.monetization.enums.SubscriptionStatus;
import com.learne.backend.monetization.repository.SubscriptionRepository;
import com.learne.backend.monetization.service.PlanTimelineService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class PlanTimelineServiceTests {
    private static final Instant NOW = Instant.parse("2026-12-12T09:00:00Z");
    private static final String EMPTY_TIMELINE_TOKEN =
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";

    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private User user;

    private PlanTimelineService planTimelineService;

    @BeforeEach
    void setUp() {
        planTimelineService = new PlanTimelineService(subscriptionRepository);
    }

    @Test
    void activeAndUpcomingUsesTheSharedTimelineQuery() {
        Subscription active = subscription(1L, PlanCode.VIP, SubscriptionStatus.ACTIVE,
                NOW.minusSeconds(3600), NOW.plusSeconds(3600));
        Subscription future = subscription(2L, PlanCode.PRO, SubscriptionStatus.ACTIVE,
                NOW.plusSeconds(60), NOW.plusSeconds(7200));
        when(subscriptionRepository.findActiveOrUpcomingByUser(user, NOW))
                .thenReturn(List.of(active, future));

        assertThat(planTimelineService.activeAndUpcoming(user, NOW)).containsExactly(active, future);
        verify(subscriptionRepository).findActiveOrUpcomingByUser(user, NOW);
    }

    @Test
    void activeAndUpcomingSplitAtNow() {
        Subscription expired = subscription(1L, PlanCode.VIP, SubscriptionStatus.ACTIVE,
                NOW.minusSeconds(7200), NOW.minusSeconds(1));
        Subscription endingNow = subscription(2L, PlanCode.PRO, SubscriptionStatus.ACTIVE,
                NOW.minusSeconds(7200), NOW);
        Subscription active = subscription(3L, PlanCode.PRO, SubscriptionStatus.ACTIVE,
                NOW.minusSeconds(60), NOW.plusSeconds(3600));
        Subscription startingNow = subscription(4L, PlanCode.VIP, SubscriptionStatus.ACTIVE,
                NOW, NOW.plusSeconds(60));
        Subscription upcoming = subscription(5L, PlanCode.PRO_PLUS, SubscriptionStatus.ACTIVE,
                NOW.plusSeconds(60), NOW.plusSeconds(7200));
        Subscription cancelledUpcoming = subscription(6L, PlanCode.VIP, SubscriptionStatus.CANCELLED,
                NOW.plusSeconds(120), NOW.plusSeconds(7200));
        List<Subscription> rows = List.of(expired, endingNow, active, startingNow, upcoming, cancelledUpcoming);

        assertThat(planTimelineService.active(rows, NOW)).containsExactly(startingNow, active);
        assertThat(planTimelineService.upcoming(rows, NOW)).containsExactly(upcoming);
    }

    @Test
    void currentPlanPrefersPlanRankThenLatestEndThenLatestId() {
        Subscription vip = subscription(1L, PlanCode.VIP, SubscriptionStatus.ACTIVE,
                NOW.minusSeconds(60), NOW.plusSeconds(7200));
        Subscription pro = subscription(2L, PlanCode.PRO, SubscriptionStatus.ACTIVE,
                NOW.minusSeconds(60), NOW.plusSeconds(3600));
        Subscription proPlus = subscription(3L, PlanCode.PRO_PLUS, SubscriptionStatus.ACTIVE,
                NOW.minusSeconds(60), NOW.plusSeconds(60));

        assertThat(planTimelineService.currentPlan(List.of(vip, pro, proPlus), NOW)).contains(proPlus);

        Subscription earlyPro = subscription(5L, PlanCode.PRO, SubscriptionStatus.ACTIVE,
                NOW.minusSeconds(60), NOW.plusSeconds(60));
        Subscription latePro = subscription(4L, PlanCode.PRO, SubscriptionStatus.ACTIVE,
                NOW.minusSeconds(60), NOW.plusSeconds(7200));

        assertThat(planTimelineService.currentPlan(List.of(earlyPro, latePro), NOW)).contains(latePro);

        Subscription lowerId = subscription(3L, PlanCode.PRO, SubscriptionStatus.ACTIVE,
                NOW.minusSeconds(60), NOW.plusSeconds(7200));

        assertThat(planTimelineService.currentPlan(List.of(lowerId, latePro), NOW)).contains(latePro);
        assertThat(planTimelineService.currentPlan(List.of(), NOW)).isEmpty();
    }

    @Test
    void nextPlanIsTheEarliestUpcomingRow() {
        Subscription active = subscription(1L, PlanCode.VIP, SubscriptionStatus.ACTIVE,
                NOW.minusSeconds(60), NOW.plusSeconds(3600));
        Subscription laterStart = subscription(2L, PlanCode.PRO, SubscriptionStatus.ACTIVE,
                NOW.plusSeconds(7200), NOW.plusSeconds(10_800));
        Subscription laterId = subscription(5L, PlanCode.VIP, SubscriptionStatus.ACTIVE,
                NOW.plusSeconds(60), NOW.plusSeconds(7200));
        Subscription earlierId = subscription(4L, PlanCode.PRO_PLUS, SubscriptionStatus.ACTIVE,
                NOW.plusSeconds(60), NOW.plusSeconds(9000));

        assertThat(planTimelineService.nextPlan(List.of(active, laterStart, laterId, earlierId), NOW))
                .contains(earlierId);
        assertThat(planTimelineService.nextPlan(List.of(active), NOW)).isEmpty();
    }

    @Test
    void rankOrdersProPlusAboveProAboveVip() {
        assertThat(planTimelineService.rank(PlanCode.PRO_PLUS))
                .isGreaterThan(planTimelineService.rank(PlanCode.PRO));
        assertThat(planTimelineService.rank(PlanCode.PRO))
                .isGreaterThan(planTimelineService.rank(PlanCode.VIP));
    }

    @Test
    void timelineEndIsNullForEmptyAndMaxEndsAtOtherwise() {
        Subscription active = subscription(1L, PlanCode.VIP, SubscriptionStatus.ACTIVE,
                NOW.minusSeconds(60), NOW.plusSeconds(3600));
        Subscription upcoming = subscription(2L, PlanCode.PRO, SubscriptionStatus.ACTIVE,
                NOW.plusSeconds(60), NOW.plusSeconds(20_000));
        Subscription expired = subscription(3L, PlanCode.PRO_PLUS, SubscriptionStatus.ACTIVE,
                NOW.minusSeconds(7200), NOW.minusSeconds(1));

        assertThat(planTimelineService.timelineEnd(List.of(), NOW)).isNull();
        assertThat(planTimelineService.timelineEnd(List.of(active, upcoming, expired), NOW))
                .isEqualTo(upcoming.getEndsAt());
    }

    @Test
    void timelineTokenIsStableForAnEmptyTimeline() {
        assertThat(planTimelineService.timelineToken(List.of())).isEqualTo(EMPTY_TIMELINE_TOKEN);
        assertThat(planTimelineService.timelineToken(List.of())).isEqualTo(EMPTY_TIMELINE_TOKEN);
    }

    @Test
    void timelineTokenChangesWhenRowsOrDatesChangeAndIgnoresInputOrder() {
        Subscription first = subscription(1L, PlanCode.VIP, SubscriptionStatus.ACTIVE,
                NOW.minusSeconds(60), NOW.plusSeconds(3600));
        Subscription second = subscription(2L, PlanCode.PRO, SubscriptionStatus.ACTIVE,
                NOW.plusSeconds(60), NOW.plusSeconds(7200));
        String token = planTimelineService.timelineToken(List.of(first, second));

        assertThat(token).isNotEqualTo(EMPTY_TIMELINE_TOKEN);
        assertThat(planTimelineService.timelineToken(List.of(second, first))).isEqualTo(token);
        assertThat(planTimelineService.timelineToken(List.of(first))).isNotEqualTo(token);

        second.setEndsAt(second.getEndsAt().plusSeconds(1));
        assertThat(planTimelineService.timelineToken(List.of(first, second))).isNotEqualTo(token);
    }

    @Test
    void timelineTokenIncludesSourceAndSkipsNothingButRowData() {
        Subscription granted = subscription(3L, PlanCode.PRO, SubscriptionStatus.ACTIVE,
                NOW, NOW.plusSeconds(3600));
        granted.setSource(SubscriptionSource.ADMIN_GRANT);
        String purchasedToken = planTimelineService.timelineToken(List.of(granted));

        granted.setSource(SubscriptionSource.PURCHASE);

        assertThat(planTimelineService.timelineToken(List.of(granted))).isNotEqualTo(purchasedToken);
    }

    @Test
    void hasActiveOrUpcomingPlanIsTrueForAFutureSamePlanRow() {
        // Active-or-upcoming includes future rows: the repository predicate only requires endsAt > now.
        when(subscriptionRepository.existsActiveOrUpcomingPlan(user, PlanCode.PRO, NOW)).thenReturn(true);

        assertThat(planTimelineService.hasActiveOrUpcomingPlan(user, PlanCode.PRO, NOW)).isTrue();
        verify(subscriptionRepository).existsActiveOrUpcomingPlan(user, PlanCode.PRO, NOW);
    }

    private Subscription subscription(Long id, PlanCode planCode, SubscriptionStatus status,
                                      Instant startsAt, Instant endsAt) {
        Subscription subscription = new Subscription();
        ReflectionTestUtils.setField(subscription, "id", id);
        subscription.setPlanCode(planCode);
        subscription.setStatus(status);
        subscription.setSource(SubscriptionSource.PURCHASE);
        subscription.setStartsAt(startsAt);
        subscription.setEndsAt(endsAt);
        return subscription;
    }
}
