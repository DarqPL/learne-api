package com.learne.backend.teacher.content.dto;

import com.learne.backend.teacher.content.entity.CourseVisibilityRequest;
import com.learne.backend.teacher.content.enums.CourseVisibilityRequestStatus;
import com.learne.backend.teacher.content.enums.CourseVisibilityRequestType;
import java.time.Instant;

public record TeacherCourseVisibilityRequestResponse(
        Long id,
        Long courseId,
        CourseVisibilityRequestType type,
        CourseVisibilityRequestStatus status,
        String reason,
        String decisionReason,
        Instant requestedAt,
        Instant decidedAt
) {
    public static TeacherCourseVisibilityRequestResponse from(CourseVisibilityRequest request) {
        return new TeacherCourseVisibilityRequestResponse(
                request.getId(),
                request.getCourse().getId(),
                request.getRequestType(),
                request.getStatus(),
                request.getReason(),
                request.getDecisionReason(),
                request.getRequestedAt(),
                request.getDecidedAt());
    }
}
