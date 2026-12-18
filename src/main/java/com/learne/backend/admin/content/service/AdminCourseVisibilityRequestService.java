package com.learne.backend.admin.content.service;

import com.learne.backend.admin.content.dto.AdminCourseVisibilityRequestResponse;
import com.learne.backend.cache.CacheInvalidationService;
import com.learne.backend.domain.auth.User;
import com.learne.backend.notification.CourseVisibilityNotificationService;
import com.learne.backend.shared.api.ApiException;
import com.learne.backend.teacher.content.entity.Course;
import com.learne.backend.teacher.content.entity.CourseVisibilityRequest;
import com.learne.backend.teacher.content.enums.ContentStatus;
import com.learne.backend.teacher.content.enums.CourseVisibilityRequestStatus;
import com.learne.backend.teacher.content.enums.CourseVisibilityRequestType;
import com.learne.backend.teacher.content.repository.CourseRepository;
import com.learne.backend.teacher.content.repository.CourseVisibilityRequestRepository;
import com.learne.backend.teacher.content.service.CourseWriteLockService;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminCourseVisibilityRequestService {
    private static final String REQUEST_NOT_FOUND_MESSAGE = "Visibility request not found.";
    private static final String NOT_PENDING_MESSAGE = "Only pending visibility requests can be decided.";

    private final CourseVisibilityRequestRepository requests;
    private final CourseRepository courses;
    private final CourseWriteLockService locks;
    private final CourseVisibilityNotificationService notifications;
    private final CacheInvalidationService caches;

    public AdminCourseVisibilityRequestService(
            CourseVisibilityRequestRepository requests,
            CourseRepository courses,
            CourseWriteLockService locks,
            CourseVisibilityNotificationService notifications,
            CacheInvalidationService caches) {
        this.requests = requests;
        this.courses = courses;
        this.locks = locks;
        this.notifications = notifications;
        this.caches = caches;
    }

    @Transactional(readOnly = true)
    public List<AdminCourseVisibilityRequestResponse> listPending() {
        return requests.findByStatusOrderByRequestedAtAscIdAsc(CourseVisibilityRequestStatus.PENDING)
                .stream()
                .map(AdminCourseVisibilityRequestResponse::from)
                .toList();
    }

    @Transactional
    public AdminCourseVisibilityRequestResponse approve(User admin, Long requestId) {
        LockedRequest locked = lock(requestId);
        Course course = locked.course();
        CourseVisibilityRequest request = locked.request();
        requirePending(request);
        Instant now = Instant.now();
        if (request.getRequestType() == CourseVisibilityRequestType.HIDE) {
            if (course.getStatus() != ContentStatus.APPROVED || course.getPublishedAt() == null) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Only approved and published courses can be hidden.");
            }
            course.setStatus(ContentStatus.HIDDEN);
            course.setHiddenAt(now);
            course.setHiddenBy(admin);
        } else {
            if (course.getStatus() != ContentStatus.HIDDEN) {
                throw new ApiException(HttpStatus.CONFLICT, "Only hidden courses can be shown again.");
            }
            course.setStatus(ContentStatus.APPROVED);
            course.setHiddenAt(null);
            course.setHiddenBy(null);
        }
        request.setStatus(CourseVisibilityRequestStatus.APPROVED);
        request.setDecisionReason(null);
        request.setDecidedBy(admin);
        request.setDecidedAt(now);
        courses.saveAndFlush(course);
        CourseVisibilityRequest saved = requests.saveAndFlush(request);
        notifications.decision(saved, CourseVisibilityRequestStatus.APPROVED);
        caches.evictGlobalCourseVisibilityChange();
        caches.evictAdminDashboard();
        caches.evictTeacherDashboard(saved.getTeacher().getId());
        return AdminCourseVisibilityRequestResponse.from(saved);
    }

    @Transactional
    public AdminCourseVisibilityRequestResponse reject(User admin, Long requestId, String reason) {
        LockedRequest locked = lock(requestId);
        CourseVisibilityRequest request = locked.request();
        requirePending(request);
        request.setStatus(CourseVisibilityRequestStatus.REJECTED);
        request.setDecisionReason(reason);
        request.setDecidedBy(admin);
        request.setDecidedAt(Instant.now());
        CourseVisibilityRequest saved = requests.saveAndFlush(request);
        notifications.decision(saved, CourseVisibilityRequestStatus.REJECTED);
        caches.evictAdminDashboard();
        caches.evictTeacherDashboard(saved.getTeacher().getId());
        return AdminCourseVisibilityRequestResponse.from(saved);
    }

    /** Course lock is acquired before the request row lock; never reverse this order. */
    private LockedRequest lock(Long requestId) {
        Long courseId = requests.findCourseIdById(requestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, REQUEST_NOT_FOUND_MESSAGE));
        Course course = locks.adminCourse(courseId);
        CourseVisibilityRequest request = requests.findLockedById(requestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, REQUEST_NOT_FOUND_MESSAGE));
        return new LockedRequest(course, request);
    }

    private void requirePending(CourseVisibilityRequest request) {
        if (request.getStatus() != CourseVisibilityRequestStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, NOT_PENDING_MESSAGE);
        }
    }

    private record LockedRequest(Course course, CourseVisibilityRequest request) {
    }
}
