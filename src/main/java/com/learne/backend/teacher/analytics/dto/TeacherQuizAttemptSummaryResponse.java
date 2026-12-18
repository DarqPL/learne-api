package com.learne.backend.teacher.analytics.dto;

import java.time.Instant;

public record TeacherQuizAttemptSummaryResponse(
        Long attemptId,
        int attemptNumber,
        Instant submittedAt,
        Integer durationSeconds,
        int scorePercent,
        boolean passed,
        int earnedXp) {
}
