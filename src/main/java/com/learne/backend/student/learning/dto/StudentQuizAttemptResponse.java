package com.learne.backend.student.learning.dto;

import java.util.List;

public record StudentQuizAttemptResponse(
        Long attemptId,
        Long enrollmentId,
        Long lessonId,
        int scorePercent,
        boolean passed,
        boolean fullReviewAvailable,
        int failedAttemptCount,
        int failedAttemptsForFullReview,
        int earnedXp,
        StudentQuizProgressResponse progress,
        StudentStatsResponse stats,
        List<StudentQuizAnswerResultResponse> answers
) {
}
