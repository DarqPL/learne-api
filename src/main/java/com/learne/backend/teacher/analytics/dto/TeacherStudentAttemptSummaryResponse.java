package com.learne.backend.teacher.analytics.dto;

import java.time.Instant;
import java.util.List;

public record TeacherStudentAttemptSummaryResponse(
        Long studentId,
        String fullName,
        String email,
        int attemptCount,
        int bestScorePercent,
        int latestScorePercent,
        boolean latestPassed,
        Instant latestSubmittedAt,
        List<TeacherQuizAttemptSummaryResponse> attempts) {
}
