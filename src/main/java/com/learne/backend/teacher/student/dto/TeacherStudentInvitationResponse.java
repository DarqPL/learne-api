package com.learne.backend.teacher.student.dto;

import java.time.Instant;

public record TeacherStudentInvitationResponse(
        String status,
        Instant requestedAt,
        Instant completedAt,
        String failureCode,
        boolean canResend) {
}
