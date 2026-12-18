package com.learne.backend.teacher.analytics.dto;

import java.util.List;

public record TeacherLessonAttemptsPageResponse(
        Long lessonId,
        long totalAttempts,
        int page,
        int size,
        long totalElements,
        int totalPages,
        List<TeacherStudentAttemptSummaryResponse> content) {
}
