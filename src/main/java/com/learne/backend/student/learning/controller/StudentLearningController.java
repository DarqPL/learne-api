package com.learne.backend.student.learning.controller;

import com.learne.backend.domain.auth.User;
import com.learne.backend.student.learning.dto.CourseRecommendationPathResponse;
import com.learne.backend.student.learning.dto.GenerateCourseRecommendationsRequest;
import com.learne.backend.student.learning.dto.GenerateLearningPathRequest;
import com.learne.backend.student.learning.dto.NextLessonRecommendationResponse;
import com.learne.backend.student.learning.dto.PlacementAttemptResponse;
import com.learne.backend.student.learning.dto.PlacementStatusResponse;
import com.learne.backend.student.learning.dto.StartStudentQuizResponse;
import com.learne.backend.student.learning.dto.SubmitPlacementRequest;
import com.learne.backend.student.learning.dto.SubmitPlacementResponse;
import com.learne.backend.student.learning.dto.SubmitQuizRequest;
import com.learne.backend.student.learning.dto.SubmitQuizResponse;
import com.learne.backend.student.learning.dto.StudentCourseDetailResponse;
import com.learne.backend.student.learning.dto.StudentCourseSummaryResponse;
import com.learne.backend.student.learning.dto.StudentDashboardResponse;
import com.learne.backend.student.learning.dto.StudentEnrollmentProgressResponse;
import com.learne.backend.student.learning.dto.StudentEnrollmentResponse;
import com.learne.backend.student.learning.dto.StudentLearningPathResponse;
import com.learne.backend.student.learning.dto.StudentQuizAttemptResponse;
import com.learne.backend.student.learning.dto.StudentQuizResponse;
import com.learne.backend.student.learning.dto.StudentStatsResponse;
import com.learne.backend.student.learning.dto.MistakeReviewDtos;
import com.learne.backend.shared.pagination.CursorPageResponse;
import com.learne.backend.student.learning.service.StudentCourseRecommendationService;
import com.learne.backend.student.learning.service.StudentLearningReadCacheService;
import com.learne.backend.student.learning.service.StudentLearningPathService;
import com.learne.backend.student.learning.service.StudentLearningService;
import com.learne.backend.student.learning.service.StudentPlacementService;
import com.learne.backend.student.learning.service.StudentMistakeReviewService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student")
class StudentLearningController {
    private final StudentLearningService studentLearningService;
    private final StudentLearningReadCacheService studentLearningReadCacheService;
    private final StudentLearningPathService studentLearningPathService;
    private final StudentPlacementService studentPlacementService;
    private final StudentCourseRecommendationService studentCourseRecommendationService;
    private final StudentMistakeReviewService studentMistakeReviewService;

    StudentLearningController(StudentLearningService studentLearningService,
                               StudentLearningReadCacheService studentLearningReadCacheService,
                               StudentLearningPathService studentLearningPathService,
                               StudentPlacementService studentPlacementService,
                               StudentCourseRecommendationService studentCourseRecommendationService,
                               StudentMistakeReviewService studentMistakeReviewService) {
        this.studentLearningService = studentLearningService;
        this.studentLearningReadCacheService = studentLearningReadCacheService;
        this.studentLearningPathService = studentLearningPathService;
        this.studentPlacementService = studentPlacementService;
        this.studentCourseRecommendationService = studentCourseRecommendationService;
        this.studentMistakeReviewService = studentMistakeReviewService;
    }

    @GetMapping("/courses")
    CursorPageResponse<StudentCourseSummaryResponse> listCourses(
            Authentication authentication,
            @RequestParam(required = false) String level,
            @RequestParam(required = false) Long teacherId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String cursor) {
        return studentLearningReadCacheService.listCourses(
                currentUser(authentication), level, teacherId, q, boundedCursorSize(size), cursor);
    }

    @GetMapping("/courses/{courseId}")
    StudentCourseDetailResponse getCourse(@PathVariable Long courseId, Authentication authentication) {
        return studentLearningReadCacheService.getCourse(currentUser(authentication), courseId);
    }

    @PostMapping("/courses/{courseId}/enroll")
    StudentEnrollmentResponse enroll(@PathVariable Long courseId, Authentication authentication) {
        return studentLearningService.enroll(currentUser(authentication), courseId);
    }

    @GetMapping("/enrollments")
    CursorPageResponse<StudentEnrollmentResponse> listEnrollments(
            Authentication authentication,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String cursor) {
        return studentLearningService.listEnrollments(currentUser(authentication), boundedCursorSize(size), cursor);
    }

    private static int boundedCursorSize(Integer size) {
        if (size == null) {
            return 20;
        }
        return Math.max(1, Math.min(size, 50));
    }

    @GetMapping("/stats")
    StudentStatsResponse getStats(Authentication authentication) {
        return studentLearningService.getStats(currentUser(authentication));
    }

    @GetMapping("/dashboard")
    StudentDashboardResponse getDashboard(Authentication authentication) {
        return studentLearningReadCacheService.getDashboard(currentUser(authentication));
    }

    @GetMapping("/enrollments/{enrollmentId}/lessons/{lessonId}/quiz")
    StudentQuizResponse getLessonQuiz(@PathVariable Long enrollmentId,
                                       @PathVariable Long lessonId,
                                       Authentication authentication) {
        return studentLearningService.getLessonQuiz(currentUser(authentication), enrollmentId, lessonId);
    }

    @PostMapping("/enrollments/{enrollmentId}/lessons/{lessonId}/quiz/start")
    StartStudentQuizResponse startLessonQuiz(@PathVariable Long enrollmentId,
                                             @PathVariable Long lessonId,
                                             Authentication authentication) {
        return studentLearningService.startLessonQuiz(currentUser(authentication), enrollmentId, lessonId);
    }

    @PostMapping("/enrollments/{enrollmentId}/lessons/{lessonId}/quiz/submit")
    SubmitQuizResponse submitLessonQuiz(@PathVariable Long enrollmentId,
                                         @PathVariable Long lessonId,
                                         @Valid @RequestBody SubmitQuizRequest request,
                                         Authentication authentication) {
        return studentLearningService.submitLessonQuiz(currentUser(authentication), enrollmentId, lessonId, request);
    }

    @GetMapping("/mistake-review/questions")
    CursorPageResponse<MistakeReviewDtos.Question> listMistakeReviewQuestions(
            Authentication authentication,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String cursor) {
        return studentMistakeReviewService.listQuestions(currentUser(authentication), size, cursor);
    }

    @PostMapping("/mistake-review/sessions")
    MistakeReviewDtos.CreateResponse createMistakeReviewSession(Authentication authentication) {
        return studentMistakeReviewService.createSession(currentUser(authentication));
    }

    @PostMapping("/mistake-review/sessions/{sessionId}/submit")
    MistakeReviewDtos.Result submitMistakeReviewSession(
            @PathVariable Long sessionId,
            @RequestBody MistakeReviewDtos.SubmitRequest request,
            Authentication authentication) {
        return studentMistakeReviewService.submit(currentUser(authentication), sessionId, request);
    }

    @GetMapping("/mistake-review/sessions/{sessionId}")
    MistakeReviewDtos.SessionResponse getMistakeReviewSession(
            @PathVariable Long sessionId,
            Authentication authentication) {
        return studentMistakeReviewService.getSession(currentUser(authentication), sessionId);
    }

    @GetMapping("/quiz-attempts/{attemptId}")
    StudentQuizAttemptResponse getQuizAttempt(@PathVariable Long attemptId, Authentication authentication) {
        return studentLearningService.getQuizAttempt(currentUser(authentication), attemptId);
    }

    @GetMapping("/enrollments/{enrollmentId}")
    StudentEnrollmentProgressResponse getEnrollment(@PathVariable Long enrollmentId, Authentication authentication) {
        return studentLearningService.getEnrollmentProgress(currentUser(authentication), enrollmentId);
    }

    @GetMapping("/enrollments/{enrollmentId}/progress")
    StudentEnrollmentProgressResponse getEnrollmentProgress(@PathVariable Long enrollmentId, Authentication authentication) {
        return studentLearningService.getEnrollmentProgress(currentUser(authentication), enrollmentId);
    }

    @PostMapping("/enrollments/{enrollmentId}/lessons/{lessonId}/start")
    StudentEnrollmentProgressResponse startLesson(@PathVariable Long enrollmentId,
                                                  @PathVariable Long lessonId,
                                                  Authentication authentication) {
        return studentLearningService.startLesson(currentUser(authentication), enrollmentId, lessonId);
    }

    @PostMapping("/enrollments/{enrollmentId}/lessons/{lessonId}/complete")
    StudentEnrollmentProgressResponse completeLesson(@PathVariable Long enrollmentId,
                                                      @PathVariable Long lessonId,
                                                      Authentication authentication) {
        return studentLearningService.completeLesson(currentUser(authentication), enrollmentId, lessonId);
    }

    @PostMapping("/learning-path/generate")
    StudentLearningPathResponse generateLearningPath(
            @Valid @RequestBody(required = false) GenerateLearningPathRequest request,
            Authentication authentication) {
        GenerateLearningPathRequest effectiveRequest = request == null
                ? new GenerateLearningPathRequest(null, null)
                : request;
        return studentLearningPathService.generate(currentUser(authentication), effectiveRequest);
    }

    @GetMapping("/learning-path/current")
    StudentLearningPathResponse currentLearningPath(Authentication authentication) {
        return studentLearningPathService.current(currentUser(authentication));
    }

    @GetMapping("/recommendations/next-lesson")
    NextLessonRecommendationResponse nextLessonRecommendation(Authentication authentication) {
        return studentLearningPathService.nextLesson(currentUser(authentication));
    }

    @PostMapping("/course-recommendations/generate")
    CourseRecommendationPathResponse generateCourseRecommendations(
            @Valid @RequestBody(required = false) GenerateCourseRecommendationsRequest request,
            Authentication authentication) {
        GenerateCourseRecommendationsRequest effectiveRequest = request == null
                ? new GenerateCourseRecommendationsRequest(null)
                : request;
        return studentCourseRecommendationService.generate(currentUser(authentication), effectiveRequest);
    }

    @GetMapping("/course-recommendations/current")
    CourseRecommendationPathResponse currentCourseRecommendations(Authentication authentication) {
        return studentCourseRecommendationService.current(currentUser(authentication));
    }

    @GetMapping("/placement/status")
    PlacementStatusResponse placementStatus(Authentication authentication) {
        return studentPlacementService.status(currentUser(authentication));
    }

    @PostMapping("/placement/skip")
    PlacementStatusResponse skipPlacement(Authentication authentication) {
        return studentPlacementService.skip(currentUser(authentication));
    }

    @PostMapping("/placement/start")
    PlacementAttemptResponse startPlacement(Authentication authentication) {
        return studentPlacementService.start(currentUser(authentication));
    }

    @GetMapping("/placement/attempts/{attemptId}")
    PlacementAttemptResponse getPlacementAttempt(@PathVariable Long attemptId, Authentication authentication) {
        return studentPlacementService.getAttempt(currentUser(authentication), attemptId);
    }

    @PostMapping("/placement/attempts/{attemptId}/submit")
    SubmitPlacementResponse submitPlacement(@PathVariable Long attemptId,
                                            @Valid @RequestBody SubmitPlacementRequest request,
                                            Authentication authentication) {
        return studentPlacementService.submit(currentUser(authentication), attemptId, request);
    }

    private User currentUser(Authentication authentication) {
        return (User) authentication.getPrincipal();
    }
}
