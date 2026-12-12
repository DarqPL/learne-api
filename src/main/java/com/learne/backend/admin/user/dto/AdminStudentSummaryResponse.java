package com.learne.backend.admin.user.dto;

import com.learne.backend.monetization.enums.PlanCode;
import java.time.Instant;
import java.time.LocalDate;

public record AdminStudentSummaryResponse(
        Long userId,
        String fullName,
        String email,
        boolean locked,
        boolean mustChangePassword,
        int totalXp,
        int currentStreakDays,
        int longestStreakDays,
        LocalDate lastActivityDate,
        long enrollmentCount,
        long completedLessonCount,
        PlanCode planCode,
        Instant planEndsAt,
        PlanCode nextPlanCode,
        Instant nextPlanStartsAt) {
}
