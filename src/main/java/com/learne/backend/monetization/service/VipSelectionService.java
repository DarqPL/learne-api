package com.learne.backend.monetization.service;

import com.learne.backend.cache.CacheInvalidationService;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.monetization.dto.VipCourseSelectionResponse;
import com.learne.backend.monetization.entity.Subscription;
import com.learne.backend.monetization.entity.VipCourseSelection;
import com.learne.backend.monetization.enums.PlanCode;
import com.learne.backend.monetization.enums.SubscriptionStatus;
import com.learne.backend.monetization.repository.SubscriptionRepository;
import com.learne.backend.monetization.repository.VipCourseSelectionRepository;
import com.learne.backend.shared.api.ApiException;
import com.learne.backend.student.learning.repository.LessonProgressRepository;
import com.learne.backend.student.learning.repository.QuizAttemptRepository;
import com.learne.backend.teacher.content.entity.Course;
import com.learne.backend.teacher.content.enums.ContentStatus;
import com.learne.backend.teacher.content.enums.CoursePricingType;
import com.learne.backend.teacher.content.repository.CourseRepository;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VipSelectionService {
    private final UserRepository userRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final VipCourseSelectionRepository vipCourseSelectionRepository;
    private final CourseRepository courseRepository;
    private final LessonProgressRepository lessonProgressRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final CacheInvalidationService cacheInvalidationService;

    public VipSelectionService(UserRepository userRepository,
                                SubscriptionRepository subscriptionRepository,
                                VipCourseSelectionRepository vipCourseSelectionRepository,
                                CourseRepository courseRepository,
                                LessonProgressRepository lessonProgressRepository,
                                QuizAttemptRepository quizAttemptRepository,
                                CacheInvalidationService cacheInvalidationService) {
        this.userRepository = userRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.vipCourseSelectionRepository = vipCourseSelectionRepository;
        this.courseRepository = courseRepository;
        this.lessonProgressRepository = lessonProgressRepository;
        this.quizAttemptRepository = quizAttemptRepository;
        this.cacheInvalidationService = cacheInvalidationService;
    }

    @Transactional(readOnly = true)
    public List<VipCourseSelectionResponse> listActiveSelections(User student) {
        Subscription subscription = activeVipSubscription(student);
        if (subscription == null) {
            return List.of();
        }
        return activeSelections(subscription).stream()
                .map(selection -> toResponse(student, selection))
                .toList();
    }

    @Transactional
    public VipCourseSelectionResponse select(User student, Long courseId) {
        return select(student, courseId, null);
    }

    @Transactional
    public VipCourseSelectionResponse select(User student, Long courseId, Long replaceSelectionId) {
        User lockedStudent = lockStudent(student);
        Subscription subscription = requireLockedActiveVip(lockedStudent);
        Course course = requireEligibleCourse(courseId);
        List<VipCourseSelection> activeSelections = activeSelections(subscription);

        for (VipCourseSelection selection : activeSelections) {
            if (selection.getCourse().getId().equals(course.getId())) {
                return toResponse(lockedStudent, selection);
            }
        }

        if (replaceSelectionId != null) {
            VipCourseSelection replaced = vipCourseSelectionRepository
                    .findByIdAndUserAndSubscriptionAndReplacedAtIsNull(replaceSelectionId, lockedStudent, subscription)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "VIP selection not found."));
            if (hasLearningActivity(lockedStudent, replaced.getCourse())) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Selected course already has learning activity and cannot be changed.");
            }
            replaced.setReplacedAt(Instant.now());
            vipCourseSelectionRepository.save(replaced);
            activeSelections = activeSelections.stream()
                    .filter(selection -> !selection.getId().equals(replaced.getId()))
                    .toList();
        }

        String level = course.getLevel().toUpperCase();
        long selectedAtLevel = activeSelections.stream()
                .filter(selection -> level.equalsIgnoreCase(selection.getLevel()))
                .count();
        if (selectedAtLevel >= quota(level)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VIP quota exceeded for " + level + ".");
        }

        VipCourseSelection selection = vipCourseSelectionRepository
                .findBySubscriptionAndCourse(subscription, course)
                .orElseGet(() -> newSelection(lockedStudent, subscription, course));
        selection.setLevel(level);
        selection.setReplacedAt(null);
        VipCourseSelectionResponse response = toResponse(lockedStudent, vipCourseSelectionRepository.save(selection));
        syncContiguousSuccessors(lockedStudent, subscription);
        evictAccessCaches(lockedStudent);
        return response;
    }

    @Transactional
    public void initializeSelectionsForNewWindow(User student, Subscription newSubscription) {
        if (student == null || newSubscription == null
                || newSubscription.getPlanCode() != PlanCode.VIP) {
            return;
        }
        subscriptionRepository.findFirstByUserAndPlanCodeAndStatusAndEndsAtOrderByIdDesc(
                        student, PlanCode.VIP, SubscriptionStatus.ACTIVE, newSubscription.getStartsAt())
                .filter(predecessor -> !predecessor.getId().equals(newSubscription.getId()))
                .ifPresent(predecessor -> copyActiveSelections(student, predecessor, newSubscription));
        syncContiguousSuccessors(student, newSubscription);
    }

    @Transactional
    public void syncContiguousSuccessors(User student, Subscription currentSubscription) {
        if (student == null || currentSubscription == null || currentSubscription.getId() == null
                || currentSubscription.getPlanCode() != PlanCode.VIP) {
            return;
        }
        Set<Long> visited = new HashSet<>();
        visited.add(currentSubscription.getId());
        Deque<Subscription> pending = new ArrayDeque<>();
        pending.add(currentSubscription);
        while (!pending.isEmpty()) {
            Subscription window = pending.removeFirst();
            List<Subscription> successors = subscriptionRepository
                    .findByUserAndPlanCodeAndStatusAndStartsAtOrderByIdAsc(
                            student, PlanCode.VIP, SubscriptionStatus.ACTIVE, window.getEndsAt());
            for (Subscription successor : successors) {
                if (!visited.add(successor.getId())) {
                    continue;
                }
                copyActiveSelections(student, window, successor);
                pending.addLast(successor);
            }
        }
    }

    private void copyActiveSelections(User student, Subscription source, Subscription target) {
        List<VipCourseSelection> sourceSelections = activeSelections(source);
        Set<Long> inheritedCourseIds = new HashSet<>();
        for (VipCourseSelection sourceSelection : sourceSelections) {
            Course course = sourceSelection.getCourse();
            inheritedCourseIds.add(course.getId());
            VipCourseSelection targetSelection = vipCourseSelectionRepository
                    .findBySubscriptionAndCourse(target, course)
                    .orElseGet(() -> newSelection(student, target, course));
            targetSelection.setLevel(sourceSelection.getLevel());
            targetSelection.setReplacedAt(null);
            vipCourseSelectionRepository.save(targetSelection);
        }
        for (VipCourseSelection targetSelection : activeSelections(target)) {
            if (!inheritedCourseIds.contains(targetSelection.getCourse().getId())) {
                targetSelection.setReplacedAt(Instant.now());
                vipCourseSelectionRepository.save(targetSelection);
            }
        }
    }

    private VipCourseSelection newSelection(User student, Subscription subscription, Course course) {
        VipCourseSelection selection = new VipCourseSelection();
        selection.setSubscription(subscription);
        selection.setUser(student);
        selection.setCourse(course);
        return selection;
    }

    @Transactional
    public void remove(User student, Long selectionId) {
        User lockedStudent = lockStudent(student);
        Subscription subscription = requireLockedActiveVip(lockedStudent);
        VipCourseSelection selection = vipCourseSelectionRepository
                .findByIdAndUserAndSubscriptionAndReplacedAtIsNull(selectionId, lockedStudent, subscription)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "VIP selection not found."));
        if (hasLearningActivity(lockedStudent, selection.getCourse())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Selected course already has learning activity and cannot be changed.");
        }
        selection.setReplacedAt(Instant.now());
        vipCourseSelectionRepository.save(selection);
        syncContiguousSuccessors(lockedStudent, subscription);
        evictAccessCaches(lockedStudent);
    }

    /**
     * Serializes selection mutations with plan writers (Admin assignment, purchase settlement, early upgrade),
     * which all lock the student row before touching subscriptions and inherited selections.
     */
    private User lockStudent(User student) {
        return userRepository.findByIdForUpdate(student.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Student not found."));
    }

    private Subscription requireLockedActiveVip(User student) {
        Subscription subscription = activeVipSubscription(student);
        if (subscription == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Active VIP subscription is required.");
        }
        return subscriptionRepository.findByIdForUpdate(subscription.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Active VIP subscription is required."));
    }

    private List<VipCourseSelection> activeSelections(Subscription subscription) {
        return vipCourseSelectionRepository.findBySubscriptionAndReplacedAtIsNullOrderBySelectedAtAsc(subscription);
    }

    private VipCourseSelectionResponse toResponse(User student, VipCourseSelection selection) {
        return VipCourseSelectionResponse.from(selection, !hasLearningActivity(student, selection.getCourse()));
    }

    private boolean hasLearningActivity(User student, Course course) {
        return lessonProgressRepository.countLearningActivityByUserAndCourse(student, course) > 0
                || quizAttemptRepository.countByUserAndCourse(student, course) > 0;
    }

    private Subscription activeVipSubscription(User student) {
        Instant now = Instant.now();
        return subscriptionRepository.findByUserAndStatusAndEndsAtAfter(student, SubscriptionStatus.ACTIVE, now)
                .stream()
                .filter(subscription -> subscription.getPlanCode() == PlanCode.VIP)
                .filter(subscription -> !subscription.getStartsAt().isAfter(now))
                .max(Comparator.comparing(Subscription::getEndsAt))
                .orElse(null);
    }

    private Course requireEligibleCourse(Long courseId) {
        if (courseId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "courseId is required.");
        }
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Course is not eligible for VIP selection."));
        if (course.getStatus() != ContentStatus.APPROVED
                || course.getPricingType() != CoursePricingType.PAID
                || "A1".equalsIgnoreCase(course.getLevel())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Course is not eligible for VIP selection.");
        }
        quota(course.getLevel().toUpperCase());
        return course;
    }

    private int quota(String level) {
        return switch (level) {
            case "A2" -> 2;
            case "B1", "B2", "C1", "C2" -> 1;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported VIP course level.");
        };
    }

    private void evictAccessCaches(User student) {
        cacheInvalidationService.evictAccessForStudent(student.getId());
        cacheInvalidationService.evictStudentLearning(student.getId());
        cacheInvalidationService.evictAdminDashboard();
    }
}
