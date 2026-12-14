package com.learne.backend.teacher.content.service;

import com.learne.backend.domain.auth.User;
import com.learne.backend.shared.api.ApiException;
import com.learne.backend.teacher.content.dto.TeacherCourseVisibilityRequestResponse;
import com.learne.backend.teacher.content.entity.Course;
import com.learne.backend.teacher.content.entity.CourseVisibilityRequest;
import com.learne.backend.teacher.content.enums.ContentStatus;
import com.learne.backend.teacher.content.enums.CourseVisibilityRequestStatus;
import com.learne.backend.teacher.content.enums.CourseVisibilityRequestType;
import com.learne.backend.teacher.content.repository.CourseVisibilityRequestRepository;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CourseVisibilityRequestService {
    private final CourseVisibilityRequestRepository requests;
    private final CourseWriteLockService locks;

    public CourseVisibilityRequestService(CourseVisibilityRequestRepository requests, CourseWriteLockService locks) {
        this.requests = requests;
        this.locks = locks;
    }

    @Transactional
    public TeacherCourseVisibilityRequestResponse request(
            User teacher, Long courseId, CourseVisibilityRequestType type, String reason) {
        Course course = locks.teacherCourse(courseId, teacher);
        if (requests.existsByCourse_IdAndStatus(courseId, CourseVisibilityRequestStatus.PENDING)) {
            throw new ApiException(HttpStatus.CONFLICT, "Course already has a pending visibility request.");
        }
        requireRequestableStatus(course, type);
        CourseVisibilityRequest request = new CourseVisibilityRequest();
        request.setCourse(course);
        request.setTeacher(teacher);
        request.setRequestType(type);
        request.setStatus(CourseVisibilityRequestStatus.PENDING);
        request.setReason(reason);
        return TeacherCourseVisibilityRequestResponse.from(requests.saveAndFlush(request));
    }

    @Transactional
    public TeacherCourseVisibilityRequestResponse cancel(User teacher, Long courseId, Long requestId) {
        locks.teacherCourse(courseId, teacher);
        CourseVisibilityRequest request = requests.findLockedById(requestId)
                .filter(candidate -> candidate.getCourse().getId().equals(courseId))
                .filter(candidate -> candidate.getTeacher().getId().equals(teacher.getId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Visibility request not found."));
        if (request.getStatus() != CourseVisibilityRequestStatus.PENDING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only pending visibility requests can be cancelled.");
        }
        request.setStatus(CourseVisibilityRequestStatus.CANCELLED);
        return TeacherCourseVisibilityRequestResponse.from(requests.saveAndFlush(request));
    }

    @Transactional(readOnly = true)
    public Optional<TeacherCourseVisibilityRequestResponse> latest(Long courseId) {
        return requests.findTopByCourse_IdOrderByRequestedAtDescIdDesc(courseId)
                .map(TeacherCourseVisibilityRequestResponse::from);
    }

    @Transactional(readOnly = true)
    public Map<Long, TeacherCourseVisibilityRequestResponse> latestByCourseIds(Collection<Long> courseIds) {
        if (courseIds == null || courseIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, TeacherCourseVisibilityRequestResponse> latest = new LinkedHashMap<>();
        for (CourseVisibilityRequest request : requests.findByCourse_IdInOrderByRequestedAtDescIdDesc(courseIds)) {
            latest.putIfAbsent(request.getCourse().getId(), TeacherCourseVisibilityRequestResponse.from(request));
        }
        return latest;
    }

    private static void requireRequestableStatus(Course course, CourseVisibilityRequestType type) {
        if (type == CourseVisibilityRequestType.HIDE) {
            if (course.getStatus() != ContentStatus.APPROVED || course.getPublishedAt() == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Only published and approved courses can be hidden.");
            }
            return;
        }
        if (course.getStatus() != ContentStatus.HIDDEN) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only hidden courses can be shown again.");
        }
    }
}
