package com.learne.backend.student.learning.service;

public final class QuizReviewPolicy {
    public static final int FAILED_ATTEMPTS_FOR_FULL_REVIEW = 5;

    private QuizReviewPolicy() {
    }

    public static boolean isFullReviewAvailable(boolean hasPassedAttempt, long failedAttemptCount) {
        return hasPassedAttempt || failedAttemptCount >= FAILED_ATTEMPTS_FOR_FULL_REVIEW;
    }
}
