package com.learne.backend.teacher.student.dto;

import com.learne.backend.domain.auth.LockSource;
import java.time.OffsetDateTime;

public record TeacherStudentResponse(
        Long id,
        String fullName,
        String email,
        boolean active,
        boolean locked,
        LockSource lockSource,
        boolean mustChangePassword,
        OffsetDateTime createdAt,
        TeacherStudentInvitationResponse invitationDelivery) {
}
