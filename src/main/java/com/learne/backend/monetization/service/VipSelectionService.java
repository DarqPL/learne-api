package com.learne.backend.monetization.service;

import com.learne.backend.cache.CacheInvalidationService;
import com.learne.backend.domain.auth.User;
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
import java.util.Comparator;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VipSelectionService {
    private final SubscriptionRepository subscriptionRepository;
    private final VipCourseSelectionRepository vipCourseSelectionRepository;
    private final CourseRepository courseRepository;
    private final LessonProgressRepository lessonProgressRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final CacheInvalidationService cacheInvalidationService;

    public VipSelectionService(SubscriptionRepository subscriptionRepository,
                                VipCourseSelectionRepository vipCourseSelectionRepository,
                                CourseRepository courseRepository,
                                LessonProgressRepository lessonProgressRepository,
                                QuizAttemptRepository quizAttemptRepository,
                                CacheInvalidationService cacheInvalidationService) {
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
        Subscription subscription = requireLockedActiveVip(student);
        Course course = requireEligibleCourse(courseId);
        List<VipCourseSelection> activeSelections = activeSelections(subscription);

        for (VipCourseSelection selection : activeSelections) {
            if (selection.getCourse().getId().equals(course.getId())) {
                return toResponse(student, selection);
            }
        }

        if (replaceSelectionId != null) {
            VipCourseSelection replaced = vipCourseSelectionRepository
                    .findByIdAndUserAndSubscriptionAndReplacedAtIsNull(replaceSelectionId, student, subscription)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "VIP selection not found."));
            if (hasLearningActivity(student, replaced.getCourse())) {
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

        VipCourseSelection selection = new VipCourseSelection();
        selection.setSubscription(subscription);
        selection.setUser(student);
        selection.setCourse(course);
        selection.setLevel(level);
        VipCourseSelectionResponse response = toResponse(student, vipCourseSelectionRepository.save(selection));
        evictAccessCaches(student);
        return response;
    }

    @Transactional
    public void remove(User student, Long selectionId) {
        Subscription subscription = requireLockedActiveVip(student);
        VipCourseSelection selection = vipCourseSelectionRepository
                .findByIdAndUserAndSubscriptionAndReplacedAtIsNull(selectionId, student, subscription)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "VIP selection not found."));
        if (hasLearningActivity(student, selection.getCourse())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Selected course already has learning activity and cannot be changed.");
        }
        selection.setReplacedAt(Instant.now());
        vipCourseSelectionRepository.save(selection);
        evictAccessCaches(student);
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
