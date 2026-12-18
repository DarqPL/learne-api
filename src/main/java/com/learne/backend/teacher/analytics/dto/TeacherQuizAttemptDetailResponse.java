package com.learne.backend.teacher.analytics.dto;

import java.time.Instant;
import java.util.List;

public record TeacherQuizAttemptDetailResponse(
        Long attemptId,
        Long lessonId,
        Long studentId,
        String studentFullName,
        String studentEmail,
        int attemptNumber,
        Instant submittedAt,
        Integer durationSeconds,
        int scorePercent,
        boolean passed,
        int earnedXp,
        List<TeacherQuizAnswerDetailResponse> answers) {
}
