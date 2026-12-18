package com.learne.backend.teacher.analytics.dto;

public record TeacherQuizAnswerDetailResponse(
        Long questionId,
        String type,
        String questionText,
        String answerText,
        Long selectedOptionId,
        String selectedOptionText,
        boolean correct,
        int scorePercent,
        int earnedXp,
        String feedback,
        String correctAnswer,
        Long correctOptionId,
        String correctOptionText,
        String explanation) {
}
