package com.learne.backend.teacher.analytics.controller;

import com.learne.backend.domain.auth.User;
import com.learne.backend.teacher.analytics.dto.TeacherLessonAttemptsPageResponse;
import com.learne.backend.teacher.analytics.dto.TeacherQuizAttemptDetailResponse;
import com.learne.backend.teacher.analytics.service.TeacherLessonAnalyticsService;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/teacher")
class TeacherLessonAnalyticsController {
    private final TeacherLessonAnalyticsService teacherLessonAnalyticsService;

    TeacherLessonAnalyticsController(TeacherLessonAnalyticsService teacherLessonAnalyticsService) {
        this.teacherLessonAnalyticsService = teacherLessonAnalyticsService;
    }

    @GetMapping("/courses/{courseId}/lessons/{lessonId}/attempts")
    TeacherLessonAttemptsPageResponse listAttempts(
            @PathVariable Long courseId,
            @PathVariable Long lessonId,
            @RequestParam(required = false) Long revisionId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String result,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            Authentication authentication) {
        return teacherLessonAnalyticsService.listAttempts(
                (User) authentication.getPrincipal(),
                courseId,
                lessonId,
                revisionId,
                q,
                from,
                to,
                result,
                page,
                size);
    }

    @GetMapping("/quiz-attempts/{attemptId}")
    TeacherQuizAttemptDetailResponse getAttemptDetail(
            @PathVariable Long attemptId,
            Authentication authentication) {
        return teacherLessonAnalyticsService.getAttemptDetail(
                (User) authentication.getPrincipal(),
                attemptId);
    }
}
