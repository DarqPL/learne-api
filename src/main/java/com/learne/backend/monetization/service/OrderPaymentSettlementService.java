package com.learne.backend.monetization.service;

import com.learne.backend.cache.CacheInvalidationService;
import com.learne.backend.domain.auth.AccountOrigin;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.monetization.entity.Coupon;
import com.learne.backend.monetization.entity.CouponRedemption;
import com.learne.backend.monetization.entity.CourseEntitlement;
import com.learne.backend.monetization.entity.Order;
import com.learne.backend.monetization.entity.OrderItem;
import com.learne.backend.monetization.entity.Subscription;
import com.learne.backend.monetization.enums.CourseEntitlementSource;
import com.learne.backend.monetization.enums.OrderStatus;
import com.learne.backend.monetization.enums.OrderType;
import com.learne.backend.monetization.enums.PlanCode;
import com.learne.backend.monetization.enums.SubscriptionSource;
import com.learne.backend.monetization.enums.SubscriptionStatus;
import com.learne.backend.monetization.repository.CouponRedemptionRepository;
import com.learne.backend.monetization.repository.CouponRepository;
import com.learne.backend.monetization.repository.CourseEntitlementRepository;
import com.learne.backend.monetization.repository.OrderRepository;
import com.learne.backend.monetization.repository.SubscriptionRepository;
import com.learne.backend.shared.api.ApiException;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderPaymentSettlementService {
    private static final long PLAN_DURATION_SECONDS = 30L * 24 * 60 * 60;

    private final OrderRepository orderRepository;
    private final CourseEntitlementRepository courseEntitlementRepository;
    private final UserRepository userRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final CouponRepository couponRepository;
    private final CouponRedemptionRepository couponRedemptionRepository;
    private final CacheInvalidationService cacheInvalidationService;
    private final PaymentConfirmationMailService paymentConfirmationMailService;
    private final PlanTimelineService planTimelineService;
    private final VipSelectionService vipSelectionService;

    public OrderPaymentSettlementService(OrderRepository orderRepository,
                                          CourseEntitlementRepository courseEntitlementRepository,
                                          UserRepository userRepository,
                                          SubscriptionRepository subscriptionRepository,
                                          CouponRepository couponRepository,
                                          CouponRedemptionRepository couponRedemptionRepository,
                                          CacheInvalidationService cacheInvalidationService,
                                          PaymentConfirmationMailService paymentConfirmationMailService,
                                          PlanTimelineService planTimelineService,
                                          VipSelectionService vipSelectionService) {
        this.orderRepository = orderRepository;
        this.courseEntitlementRepository = courseEntitlementRepository;
        this.userRepository = userRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.couponRepository = couponRepository;
        this.couponRedemptionRepository = couponRedemptionRepository;
        this.cacheInvalidationService = cacheInvalidationService;
        this.paymentConfirmationMailService = paymentConfirmationMailService;
        this.planTimelineService = planTimelineService;
        this.vipSelectionService = vipSelectionService;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public Order markPaid(Long orderId, Instant paidAt) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found."));
        return settleLockedOrder(order, paidAt);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public SepaySettlementResult settleSepayPayment(String paymentReference, Long amountVnd, Instant paidAt) {
        Order order = orderRepository.findByPaymentReferenceForUpdate(paymentReference).orElse(null);
        if (order == null) {
            return new SepaySettlementResult(null, false, "Payment reference did not match an order.");
        }
        if (!Long.valueOf(order.getFinalAmountVnd()).equals(amountVnd)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Insufficient amount or amount mismatch.");
        }
        if (order.getStatus() == OrderStatus.PAID) {
            return new SepaySettlementResult(order, true, null);
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            return new SepaySettlementResult(order, false, "Order is not pending payment.");
        }
        return new SepaySettlementResult(settleLockedOrder(order, paidAt), true, null);
    }

    private Order settleLockedOrder(Order order, Instant paidAt) {
        if (order.getStatus() == OrderStatus.PAID) {
            return order;
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only pending orders can be marked paid.");
        }
        if (order.getExpiresAt().isBefore(paidAt)) {
            order.setStatus(OrderStatus.EXPIRED);
            order.setDedupeKey(null);
            orderRepository.save(order);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Order has expired.");
        }

        User lockedUser = userRepository.findByIdForUpdate(order.getUser().getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order user not found."));
        if (isIneligibleProPlusSettlement(order, lockedUser)) {
            order.setStatus(OrderStatus.PAID);
            order.setPaidAt(paidAt);
            order.setSettlementReviewRequired(true);
            Order savedOrder = orderRepository.save(order);
            evictAccessCaches(savedOrder);
            return savedOrder;
        }
        Coupon coupon = lockAndValidateCouponUsage(order);
        try {
            order.setStatus(OrderStatus.PAID);
            order.setPaidAt(paidAt);
            if (order.getOrderType() == OrderType.PLAN_SUBSCRIPTION) {
                createSubscription(order, paidAt);
            } else {
                for (OrderItem item : order.getItems()) {
                    if (item.getCourse() == null) {
                        continue;
                    }
                    if (courseEntitlementRepository.existsActiveCourseAccess(order.getUser(), item.getCourse(), paidAt)) {
                        continue;
                    }
                    CourseEntitlement entitlement = new CourseEntitlement();
                    entitlement.setUser(order.getUser());
                    entitlement.setCourse(item.getCourse());
                    entitlement.setOrder(order);
                    entitlement.setSource(CourseEntitlementSource.COURSE_PURCHASE);
                    entitlement.setStartsAt(paidAt);
                    courseEntitlementRepository.save(entitlement);
                }
            }
            createCouponRedemptionIfNeeded(order, coupon, paidAt);

            Order savedOrder = orderRepository.save(order);
            paymentConfirmationMailService.enqueue(savedOrder);
            evictAccessCaches(savedOrder);
            return savedOrder;
        } catch (RuntimeException failure) {
            // ApiException is excluded by existing outer transactions and may be caught by SePay.
            // Once paid/access mutations begin, every failure must still abort the whole transaction.
            org.springframework.transaction.interceptor.TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            throw failure;
        }
    }

    private boolean isIneligibleProPlusSettlement(Order order, User lockedUser) {
        if (order.getOrderType() != OrderType.PLAN_SUBSCRIPTION) {
            return false;
        }
        if (lockedUser.getAccountOrigin() == AccountOrigin.TEACHER_CREATED) {
            return false;
        }
        return order.getItems().stream().anyMatch(item -> item.getPlanCode() == PlanCode.PRO_PLUS);
    }

    private void evictAccessCaches(Order order) {
        cacheInvalidationService.evictAccessForStudent(order.getUser().getId());
        cacheInvalidationService.evictStudentLearning(order.getUser().getId());
        cacheInvalidationService.evictAdminDashboard();
    }

    public record SepaySettlementResult(Order order, boolean processed, String ignoredReason) {
    }

    private Coupon lockAndValidateCouponUsage(Order order) {
        if (order.getCouponId() == null || order.getDiscountAmountVnd() == null || order.getDiscountAmountVnd() <= 0) {
            return null;
        }
        if (couponRedemptionRepository.existsByOrderId(order.getId())) {
            return null;
        }
        Coupon coupon = couponRepository.findByIdForUpdate(order.getCouponId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Coupon not found."));
        if (coupon.getUsageLimitTotal() != null
                && couponRedemptionRepository.countByCouponId(coupon.getId()) >= coupon.getUsageLimitTotal()) {
            throw new ApiException(HttpStatus.CONFLICT, "Coupon usage limit has been reached.");
        }
        if (coupon.getUsageLimitPerUser() != null
                && couponRedemptionRepository.countByCouponIdAndUser(coupon.getId(), order.getUser()) >= coupon.getUsageLimitPerUser()) {
            throw new ApiException(HttpStatus.CONFLICT, "Coupon usage limit has been reached.");
        }
        return coupon;
    }

    private void createCouponRedemptionIfNeeded(Order order, Coupon coupon, Instant paidAt) {
        if (coupon == null || couponRedemptionRepository.existsByOrderId(order.getId())) {
            return;
        }
        CouponRedemption redemption = new CouponRedemption();
        redemption.setCoupon(coupon);
        redemption.setUser(order.getUser());
        redemption.setOrder(order);
        redemption.setDiscountAmountVnd(order.getDiscountAmountVnd());
        redemption.setRedeemedAt(paidAt);
        couponRedemptionRepository.save(redemption);
    }

    private void createSubscription(Order order, Instant paidAt) {
        List<Subscription> timeline = planTimelineService.activeAndUpcoming(order.getUser(), paidAt);
        Instant timelineEnd = planTimelineService.timelineEnd(timeline, paidAt);
        Instant normalStart = timelineEnd == null ? paidAt : timelineEnd;
        Instant normalEnd = normalStart.plusSeconds(PLAN_DURATION_SECONDS);
        boolean earlyUpgrade = order.isUpgradeNow()
                && order.getItems().stream().anyMatch(item -> item.getPlanCode() == PlanCode.PRO)
                && planTimelineService.canUpgradeVipToPro(timeline, paidAt);
        if (earlyUpgrade) {
            cancelActiveVip(timeline, order, paidAt);
        }
        for (OrderItem item : order.getItems()) {
            if (item.getPlanCode() == null) {
                continue;
            }
            boolean activateEarly = earlyUpgrade && item.getPlanCode() == PlanCode.PRO;
            Subscription subscription = new Subscription();
            subscription.setUser(order.getUser());
            subscription.setPlanCode(item.getPlanCode());
            subscription.setStatus(SubscriptionStatus.ACTIVE);
            subscription.setSource(SubscriptionSource.PURCHASE);
            if (activateEarly) {
                subscription.setStartsAt(paidAt);
                subscription.setEndsAt(paidAt.plusSeconds(PLAN_DURATION_SECONDS));
                subscription.setOriginalStartsAt(normalStart);
                subscription.setOriginalEndsAt(normalEnd);
                subscription.setActivatedEarlyAt(paidAt);
                subscription.setActivatedEarlyBy(order.getUser());
            } else {
                subscription.setStartsAt(normalStart);
                subscription.setEndsAt(normalEnd);
            }
            subscription.setOrder(order);
            Subscription saved = subscriptionRepository.save(subscription);
            if (item.getPlanCode() == PlanCode.VIP) {
                vipSelectionService.initializeSelectionsForNewWindow(order.getUser(), saved);
            }
        }
    }

    private void cancelActiveVip(List<Subscription> timeline, Order order, Instant paidAt) {
        planTimelineService.singleActivePurchasedVip(timeline, paidAt).ifPresent(vip -> {
            vip.setStatus(SubscriptionStatus.CANCELLED);
            vip.setCancelledBy(order.getUser());
            vip.setCancelledAt(paidAt);
            vip.setCancelReason("Upgraded to PRO immediately.");
            subscriptionRepository.save(vip);
        });
    }
}
