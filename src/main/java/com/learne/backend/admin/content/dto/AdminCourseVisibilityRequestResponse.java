package com.learne.backend.admin.content.dto;

import com.learne.backend.domain.auth.User;
import com.learne.backend.teacher.content.entity.Course;
import com.learne.backend.teacher.content.entity.CourseVisibilityRequest;
import com.learne.backend.teacher.content.enums.ContentStatus;
import com.learne.backend.teacher.content.enums.CoursePricingType;
import com.learne.backend.teacher.content.enums.CourseType;
import com.learne.backend.teacher.content.enums.CourseVisibilityRequestStatus;
import com.learne.backend.teacher.content.enums.CourseVisibilityRequestType;
import java.time.Instant;

public record AdminCourseVisibilityRequestResponse(
        Long id,
        Long courseId,
        String courseName,
        String courseDescription,
        String courseLevel,
        CourseType courseType,
        CoursePricingType pricingType,
        Long priceAmountVnd,
        ContentStatus courseStatus,
        Instant publishedAt,
        Long teacherId,
        String teacherName,
        String teacherEmail,
        CourseVisibilityRequestType type,
        CourseVisibilityRequestStatus status,
        String reason,
        String decisionReason,
        Instant requestedAt,
        Instant decidedAt,
        String decidedByName
) {
    public static AdminCourseVisibilityRequestResponse from(CourseVisibilityRequest request) {
        Course course = request.getCourse();
        User teacher = request.getTeacher();
        User decidedBy = request.getDecidedBy();
        return new AdminCourseVisibilityRequestResponse(
                request.getId(),
                course.getId(),
                course.getName(),
                course.getDescription(),
                course.getLevel(),
                course.getType(),
                course.getPricingType(),
                course.getPriceAmountVnd(),
                course.getStatus(),
                course.getPublishedAt(),
                teacher.getId(),
                teacher.getFullName(),
                teacher.getEmail(),
                request.getRequestType(),
                request.getStatus(),
                request.getReason(),
                request.getDecisionReason(),
                request.getRequestedAt(),
                request.getDecidedAt(),
                decidedBy == null ? null : decidedBy.getFullName());
    }
}
