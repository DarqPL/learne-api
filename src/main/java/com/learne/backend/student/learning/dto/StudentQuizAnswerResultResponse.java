package com.learne.backend.student.learning.dto;

public record StudentQuizAnswerResultResponse(
        Long questionId,
        String type,
        String questionText,
        String answerText,
        Long selectedOptionId,
        String selectedOptionText,
        Boolean correct,
        Integer scorePercent,
        Integer earnedXp,
        String gradingMethod,
        String feedback,
        String correctAnswer,
        Long correctOptionId,
        String correctOptionText,
        String explanation
) {
}
