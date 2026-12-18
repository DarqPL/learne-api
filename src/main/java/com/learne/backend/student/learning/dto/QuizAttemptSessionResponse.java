package com.learne.backend.student.learning.dto;

import com.learne.backend.student.learning.entity.QuizAttemptSession;
import java.time.Instant;

public record QuizAttemptSessionResponse(
        Long id,
        Instant startedAt,
        Instant expiresAt
) {
    public static QuizAttemptSessionResponse from(QuizAttemptSession session) {
        return new QuizAttemptSessionResponse(session.getId(), session.getStartedAt(), session.getExpiresAt());
    }
}
