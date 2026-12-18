package com.learne.backend.student.learning.dto;

public record StartStudentQuizResponse(
        StudentQuizResponse quiz,
        QuizAttemptSessionResponse attemptSession
) {
}
