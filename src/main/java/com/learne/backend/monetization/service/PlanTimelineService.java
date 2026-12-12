package com.learne.backend.monetization.service;

import com.learne.backend.domain.auth.User;
import com.learne.backend.monetization.entity.Subscription;
import com.learne.backend.monetization.enums.PlanCode;
import com.learne.backend.monetization.enums.SubscriptionSource;
import com.learne.backend.monetization.enums.SubscriptionStatus;
import com.learne.backend.monetization.repository.SubscriptionRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlanTimelineService {
    private static final Comparator<Subscription> TIMELINE_ORDER =
            Comparator.comparing(Subscription::getEndsAt).thenComparing(Subscription::getId);

    private final SubscriptionRepository subscriptionRepository;

    public PlanTimelineService(SubscriptionRepository subscriptionRepository) {
        this.subscriptionRepository = subscriptionRepository;
    }

    @Transactional(readOnly = true)
    public List<Subscription> activeAndUpcoming(User user, Instant now) {
        return subscriptionRepository.findActiveOrUpcomingByUser(user, now);
    }

    public List<Subscription> active(List<Subscription> rows, Instant now) {
        return rows.stream()
                .filter(row -> isActive(row, now))
                .sorted(TIMELINE_ORDER)
                .toList();
    }

    public List<Subscription> upcoming(List<Subscription> rows, Instant now) {
        return rows.stream()
                .filter(row -> isUpcoming(row, now))
                .sorted(TIMELINE_ORDER)
                .toList();
    }

    public Optional<Subscription> currentPlan(List<Subscription> rows, Instant now) {
        Comparator<Subscription> ranking = Comparator
                .comparingInt((Subscription row) -> rank(row.getPlanCode()))
                .thenComparing(Subscription::getEndsAt)
                .thenComparing(Subscription::getId);
        return active(rows, now).stream().max(ranking);
    }

    public Optional<Subscription> nextPlan(List<Subscription> rows, Instant now) {
        Comparator<Subscription> earliest = Comparator
                .comparing(Subscription::getStartsAt)
                .thenComparing(Subscription::getId);
        return upcoming(rows, now).stream().min(earliest);
    }

    public Optional<Subscription> singleActivePurchasedVip(List<Subscription> rows, Instant now) {
        List<Subscription> active = active(rows, now);
        if (active.size() != 1) {
            return Optional.empty();
        }
        Subscription candidate = active.get(0);
        if (candidate.getPlanCode() != PlanCode.VIP
                || candidate.getSource() != SubscriptionSource.PURCHASE) {
            return Optional.empty();
        }
        return Optional.of(candidate);
    }

    public boolean canUpgradeVipToPro(List<Subscription> rows, Instant now) {
        return singleActivePurchasedVip(rows, now).isPresent() && upcoming(rows, now).isEmpty();
    }

    public Instant timelineEnd(List<Subscription> rows, Instant now) {
        return rows.stream()
                .filter(row -> isActiveOrUpcoming(row, now))
                .map(Subscription::getEndsAt)
                .max(Instant::compareTo)
                .orElse(null);
    }

    public String timelineToken(List<Subscription> rows) {
        String canonical = rows.stream()
                .sorted(Comparator.comparing(Subscription::getId))
                .map(row -> String.join("|",
                        String.valueOf(row.getId()),
                        row.getPlanCode().name(),
                        row.getSource().name(),
                        String.valueOf(row.getStartsAt().toEpochMilli()),
                        String.valueOf(row.getEndsAt().toEpochMilli())))
                .collect(Collectors.joining("\n"));
        return sha256Hex(canonical);
    }

    @Transactional(readOnly = true)
    public boolean hasActiveOrUpcomingPlan(User user, PlanCode planCode, Instant now) {
        return subscriptionRepository.existsActiveOrUpcomingPlan(user, planCode, now);
    }

    public int rank(PlanCode planCode) {
        return switch (planCode) {
            case PRO_PLUS -> 3;
            case PRO -> 2;
            case VIP -> 1;
        };
    }

    private boolean isActive(Subscription subscription, Instant now) {
        return isActiveStatus(subscription)
                && !subscription.getStartsAt().isAfter(now)
                && subscription.getEndsAt().isAfter(now);
    }

    private boolean isUpcoming(Subscription subscription, Instant now) {
        return isActiveStatus(subscription)
                && subscription.getStartsAt().isAfter(now)
                && subscription.getEndsAt().isAfter(now);
    }

    private boolean isActiveOrUpcoming(Subscription subscription, Instant now) {
        return isActiveStatus(subscription) && subscription.getEndsAt().isAfter(now);
    }

    private boolean isActiveStatus(Subscription subscription) {
        return subscription.getStatus() == SubscriptionStatus.ACTIVE;
    }

    private String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }
}
