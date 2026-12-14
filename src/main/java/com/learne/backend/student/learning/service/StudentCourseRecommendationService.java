package com.learne.backend.student.learning.service;

import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.monetization.enums.AiUsageFeature;
import com.learne.backend.monetization.service.AiUsageGuard;
import com.learne.backend.shared.api.ApiException;
import com.learne.backend.student.learning.ai.AiCourseRecommendationRequest;
import com.learne.backend.student.learning.ai.AiCourseRecommendationResponse;
import com.learne.backend.student.learning.ai.AiLearningPathClient;
import com.learne.backend.student.learning.dto.CourseRecommendationItemResponse;
import com.learne.backend.student.learning.dto.CourseRecommendationPathResponse;
import com.learne.backend.student.learning.dto.GenerateCourseRecommendationsRequest;
import com.learne.backend.student.learning.dto.RecommendationGuidanceResponse;
import com.learne.backend.student.learning.entity.CourseEnrollment;
import com.learne.backend.student.learning.entity.CourseRecommendationItem;
import com.learne.backend.student.learning.entity.CourseRecommendationPath;
import com.learne.backend.student.learning.enums.LearningPathSource;
import com.learne.backend.student.learning.enums.LearningPathStatus;
import com.learne.backend.student.learning.repository.CourseEnrollmentRepository;
import com.learne.backend.student.learning.repository.CourseRecommendationCoverageRow;
import com.learne.backend.student.learning.repository.CourseRecommendationItemRepository;
import com.learne.backend.student.learning.repository.CourseRecommendationPathRepository;
import com.learne.backend.student.learning.service.CourseRecommendationCandidateSelector.CourseCoverage;
import com.learne.backend.student.learning.service.CourseRecommendationCandidateSelector.SelectedCandidate;
import com.learne.backend.teacher.content.entity.Course;
import com.learne.backend.teacher.content.enums.ContentStatus;
import com.learne.backend.teacher.content.repository.CourseRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class StudentCourseRecommendationService {
    public static final int DEFAULT_MAX_ITEMS = 8;
    public static final int MAX_ITEMS = 12;
    /** Response-only status: no path row is created and the prior active path is unchanged. */
    public static final String STATUS_NO_MATCH = "NO_MATCH";

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {
    };

    private final CourseRepository courseRepository;
    private final CourseEnrollmentRepository courseEnrollmentRepository;
    private final CourseRecommendationPathRepository courseRecommendationPathRepository;
    private final CourseRecommendationItemRepository courseRecommendationItemRepository;
    private final AiLearningPathClient aiLearningPathClient;
    private final AiUsageGuard aiUsageGuard;
    private final ObjectMapper objectMapper;
    private final PlatformTransactionManager transactionManager;
    private final RecommendationEvidenceBuilder evidenceBuilder;
    private final RecommendationGuidanceBuilder guidanceBuilder;

    public StudentCourseRecommendationService(
            CourseRepository courseRepository,
            CourseEnrollmentRepository courseEnrollmentRepository,
            CourseRecommendationPathRepository courseRecommendationPathRepository,
            CourseRecommendationItemRepository courseRecommendationItemRepository,
            AiLearningPathClient aiLearningPathClient,
            AiUsageGuard aiUsageGuard,
            ObjectMapper objectMapper,
            PlatformTransactionManager transactionManager,
            RecommendationEvidenceBuilder evidenceBuilder,
            RecommendationGuidanceBuilder guidanceBuilder) {
        this.courseRepository = courseRepository;
        this.courseEnrollmentRepository = courseEnrollmentRepository;
        this.courseRecommendationPathRepository = courseRecommendationPathRepository;
        this.courseRecommendationItemRepository = courseRecommendationItemRepository;
        this.aiLearningPathClient = aiLearningPathClient;
        this.aiUsageGuard = aiUsageGuard;
        this.objectMapper = objectMapper;
        this.transactionManager = transactionManager;
        this.evidenceBuilder = evidenceBuilder;
        this.guidanceBuilder = guidanceBuilder;
    }

    public CourseRecommendationPathResponse generate(User student, GenerateCourseRecommendationsRequest request) {
        requireStudent(student);
        int maxItems = boundedMaxItems(request);
        GenerateContext context = readOnlyTransaction(() -> generateContext(student, maxItems));

        if (context.candidates().isEmpty()) {
            // Zero eligible candidates short-circuit before the AI call and before accepted usage is
            // recorded. A no-match response is successful and never replaces the active path.
            return noMatchResponse(context.evidence(), false);
        }

        // Accepted usage is recorded only when a real AI call is about to be made. No-match after the
        // call still consumed a real AI invocation, so it is counted; the zero-candidate path above is
        // not.
        aiUsageGuard.recordAcceptedUsage(student, AiUsageFeature.COURSE_RECOMMENDATION);
        AiCourseRecommendationResponse aiResponse = aiLearningPathClient.generateCourseRecommendations(context.aiRequest());

        return writeTransaction(() -> saveOrNoMatch(student, context, maxItems, aiResponse));
    }

    @Transactional(readOnly = true)
    public CourseRecommendationPathResponse current(User student) {
        requireStudent(student);
        CourseRecommendationPath path = courseRecommendationPathRepository
                .findFirstByUserAndStatusOrderByGeneratedAtDesc(student, LearningPathStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Course recommendation path not found."));
        Map<Long, CourseEnrollment> enrollments = enrollmentsByCourseId(student);
        List<CourseRecommendationItem> persistedItems =
                courseRecommendationItemRepository.findByPathOrderBySequenceOrderAsc(path);
        List<CourseRecommendationItem> visibleItems = persistedItems.stream()
                .filter(item -> item.getCourse().getStatus() == ContentStatus.APPROVED)
                .toList();
        // A historical path that never had items keeps its empty response; a path whose every item
        // has since been hidden or unapproved must not reveal its existence.
        if (!persistedItems.isEmpty() && visibleItems.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Course recommendation path not found.");
        }
        return toResponse(path, visibleItems, enrollments);
    }

    private GenerateContext generateContext(User student, int maxItems) {
        Map<Long, CourseEnrollment> enrollments = enrollmentsByCourseId(student);
        RecommendationEvidence evidence = evidenceBuilder.build(student, List.copyOf(enrollments.values()));
        Map<Long, Course> eligibleCourses = courseRepository
                .findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED).stream()
                .filter(this::hasApprovedNonPlacementLesson)
                .collect(Collectors.toMap(Course::getId, Function.identity(), (first, ignored) -> first, LinkedHashMap::new));
        // An empty eligible set is a valid no-match input for the caller. Candidate assembly must not
        // turn "the catalog has no suitable approved course" into an error here.
        List<CourseRecommendationCoverageRow> coverageRows = eligibleCourses.isEmpty()
                ? List.of()
                : courseRepository.findApprovedRecommendationCoverage(ContentStatus.APPROVED);

        Map<Long, Course> candidates = new LinkedHashMap<>();
        Map<Long, CourseCoverage> coverageByCourseId = new LinkedHashMap<>();
        for (SelectedCandidate selected : CourseRecommendationCandidateSelector.select(
                evidence, eligibleCourses.keySet(), coverageRows)) {
            Course course = eligibleCourses.get(selected.courseId());
            if (course == null) {
                continue;
            }
            candidates.put(course.getId(), course);
            coverageByCourseId.put(course.getId(), selected.coverage());
        }

        AiCourseRecommendationRequest aiRequest = toAiRequest(
                evidence, enrollments, candidates, coverageByCourseId, maxItems);
        return new GenerateContext(evidence, candidates, enrollments, aiRequest);
    }

    private AiCourseRecommendationRequest toAiRequest(RecommendationEvidence evidence,
            Map<Long, CourseEnrollment> enrollments, Map<Long, Course> candidates,
            Map<Long, CourseCoverage> coverageByCourseId, int maxItems) {
        RecommendationEvidence.PlacementAttemptEvidence placement = evidence.placement();
        boolean placementEvidence = RecommendationEvidence.SOURCE_PLACEMENT.equals(evidence.evidenceSource());
        String legacyLevel = placementEvidence && placement != null && placement.profile() == null
                ? levelForScore(placement.scorePercent() == null ? 0 : placement.scorePercent())
                : null;

        AiCourseRecommendationRequest.AssessmentSummaryPayload assessmentSummary = placementEvidence && placement != null
                ? new AiCourseRecommendationRequest.AssessmentSummaryPayload(
                        placement.attemptId(),
                        legacyLevel,
                        placement.profile() == null ? placement.scorePercent() : null,
                        placement.completedAt(),
                        placement.profile() == null ? null : placement.profile().totalCorrect(),
                        placement.profile() == null ? null : placement.profile().totalItems())
                : null;

        List<AiCourseRecommendationRequest.SkillStatPayload> skillStats = evidence.skillAggregates().stream()
                .map(aggregate -> {
                    // Send answered-based counts. A skill with zero answered items must not be presented
                    // to the AI as "0 of 18": that reads as a measured failure instead of skipped
                    // evidence. Per-level totals remain available in skillProfiles.
                    int answered = Math.max(0, Math.min(aggregate.answeredCount(), aggregate.totalCount()));
                    Integer scorePercent = answered == 0
                            ? null
                            : percent(Math.min(aggregate.correctCount(), answered), answered);
                    return new AiCourseRecommendationRequest.SkillStatPayload(
                            aggregate.skill(),
                            scorePercent,
                            answered,
                            aggregate.weakKnowledgePoints(),
                            Math.min(aggregate.correctCount(), answered),
                            answered);
                })
                .toList();

        List<AiCourseRecommendationRequest.SkillProfilePayload> skillProfiles =
                placementEvidence && placement != null && placement.profile() != null
                        ? placement.profile().skills().stream().map(this::toSkillProfilePayload).toList()
                        : List.of();

        AiCourseRecommendationRequest.LearningHistoryPayload learningHistory =
                new AiCourseRecommendationRequest.LearningHistoryPayload(
                        evidence.recentCourses().stream().map(RecommendationEvidence.RecentCourseEvidence::courseId).toList(),
                        evidence.recentLessonTitles(),
                        evidence.weakKnowledgePoints(),
                        evidence.recentCourses().stream()
                                .map(course -> new AiCourseRecommendationRequest.RecentCoursePayload(
                                        course.courseId(), course.title(), course.level()))
                                .toList());

        return new AiCourseRecommendationRequest(
                new AiCourseRecommendationRequest.StudentPayload(UUID.randomUUID().toString(), legacyLevel),
                assessmentSummary,
                skillStats,
                learningHistory,
                candidates.values().stream()
                        .map(course -> toCandidatePayload(
                                course,
                                enrollments.containsKey(course.getId()),
                                coverageByCourseId.getOrDefault(course.getId(),
                                        new CourseCoverage(List.of(), List.of(), List.of(), List.of()))))
                        .toList(),
                new AiCourseRecommendationRequest.ConstraintPayload(maxItems, new ArrayList<>(candidates.keySet())),
                evidence.evidenceSource(),
                PlacementScoreProfileCalculator.WRITING_NOT_ASSESSED,
                skillProfiles);
    }

    private AiCourseRecommendationRequest.SkillProfilePayload toSkillProfilePayload(
            com.learne.backend.student.learning.dto.PlacementSkillProfileResponse skill) {
        return new AiCourseRecommendationRequest.SkillProfilePayload(
                skill.skill(),
                skill.indicativeBand(),
                skill.confidence(),
                skill.correctCount(),
                skill.totalCount(),
                skill.weakKnowledgePoints(),
                skill.cells().stream()
                        .map(cell -> new AiCourseRecommendationRequest.SkillCellPayload(
                                cell.skill(),
                                cell.cefrLevel(),
                                cell.correctCount(),
                                cell.totalCount(),
                                cell.passed(),
                                cell.answeredCount()))
                        .toList());
    }

    private Integer percent(int correct, int total) {
        return total == 0 ? 0 : Math.round((float) correct * 100 / total);
    }

    private CourseRecommendationPathResponse saveOrNoMatch(User student, GenerateContext context, int maxItems,
            AiCourseRecommendationResponse aiResponse) {
        Map<Long, Course> revalidated = revalidatedEligibleCourses();
        List<CourseRecommendationItem> items = validRecommendations(
                aiResponse, context.candidates().keySet(), revalidated, maxItems);
        if (items.isEmpty()) {
            // Zero valid AI recommendations or every submitted candidate lost eligibility. This is a
            // response-only no-match: nothing is written and the previous active path stays active.
            return noMatchResponse(context.evidence(), true);
        }

        courseRecommendationPathRepository.findByUserAndStatusForUpdate(student, LearningPathStatus.ACTIVE)
                .forEach(path -> path.setStatus(LearningPathStatus.ARCHIVED));
        courseRecommendationPathRepository.flush();

        CourseRecommendationPath path = new CourseRecommendationPath();
        path.setUser(student);
        path.setStatus(LearningPathStatus.ACTIVE);
        path.setSource(LearningPathSource.AI_SERVICE);
        path.setGeneratedAt(Instant.now());
        path.setWeaknessesJson(serializeWeaknesses(aiResponse.weaknesses()));
        RecommendationGuidanceResponse guidance = guidanceBuilder.build(context.evidence(), false, true);
        path.setEvidenceSource(context.evidence().evidenceSource());
        path.setGuidanceJson(serializeGuidance(guidance));
        CourseRecommendationPath savedPath = courseRecommendationPathRepository.save(path);

        for (CourseRecommendationItem item : items) {
            item.setPath(savedPath);
            savedPath.getItems().add(item);
        }
        courseRecommendationItemRepository.saveAll(items);

        return toResponse(savedPath, items, context.enrollmentsByCourseId());
    }

    /**
     * Re-reads catalog eligibility inside the write transaction, immediately before persistence. A
     * course that was approved and had an approved non-placement lesson during ranking can lose that
     * status while the AI call is in flight.
     */
    private Map<Long, Course> revalidatedEligibleCourses() {
        return courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED).stream()
                .filter(this::hasApprovedNonPlacementLesson)
                .collect(Collectors.toMap(Course::getId, Function.identity(),
                        (first, ignored) -> first, LinkedHashMap::new));
    }

    /**
     * Validates the AI output against the submitted candidate set and revalidated eligibility.
     *
     * <p>An unknown, duplicate, non-positive, or out-of-range score entry is discarded rather than
     * failing the whole request: the contract says the backend keeps valid IDs. A malformed response
     * as a whole (null body or a missing recommendation array) is a provider contract failure and
     * maps to service-unavailable, never to no-match.</p>
     */
    private List<CourseRecommendationItem> validRecommendations(AiCourseRecommendationResponse aiResponse,
            Set<Long> submittedCandidateIds, Map<Long, Course> revalidatedCandidates, int maxItems) {
        if (aiResponse == null || aiResponse.recommendations() == null) {
            // A transport-level empty body or missing recommendation array is a malformed contract, not
            // evidence that the catalog lacks a match.
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "AI service returned an invalid course recommendation response.");
        }
        List<CourseRecommendationItem> items = new ArrayList<>();
        Set<Long> seenCourseIds = new HashSet<>();
        for (AiCourseRecommendationResponse.RecommendationPayload recommendation : aiResponse.recommendations()) {
            if (items.size() >= maxItems || recommendation == null || recommendation.courseId() == null) {
                continue;
            }
            if (!submittedCandidateIds.contains(recommendation.courseId())) {
                // The AI may only choose from the exact candidate set it was given. An out-of-set ID is
                // untrusted output and is discarded; it does not invalidate valid siblings.
                continue;
            }
            Course course = revalidatedCandidates.get(recommendation.courseId());
            if (course == null) {
                // A still-submitted candidate that is no longer eligible is stale and is discarded.
                continue;
            }
            BigDecimal score = recommendation.score();
            if (score == null || score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(BigDecimal.ONE) > 0) {
                continue;
            }
            if (!seenCourseIds.add(recommendation.courseId())) {
                continue;
            }
            CourseRecommendationItem item = new CourseRecommendationItem();
            item.setCourse(course);
            item.setSequenceOrder(items.size() + 1);
            item.setReason(blankToDefaultReason(recommendation.reason()));
            item.setScore(score);
            items.add(item);
        }
        return items;
    }

    private CourseRecommendationPathResponse noMatchResponse(RecommendationEvidence evidence,
            boolean catalogHadCandidates) {
        RecommendationGuidanceResponse guidance = guidanceBuilder.build(evidence, true, catalogHadCandidates);
        return new CourseRecommendationPathResponse(
                null,
                STATUS_NO_MATCH,
                null,
                null,
                List.of(),
                List.of(),
                evidence.evidenceSource(),
                guidance);
    }

    private CourseRecommendationPathResponse toResponse(CourseRecommendationPath path, List<CourseRecommendationItem> items,
            Map<Long, CourseEnrollment> enrollmentsByCourseId) {
        return new CourseRecommendationPathResponse(
                path.getId(),
                path.getStatus().name(),
                path.getGeneratedAt(),
                path.getSource().name(),
                parseWeaknesses(path.getWeaknessesJson()),
                items.stream().map(item -> toItemResponse(item, enrollmentsByCourseId.get(item.getCourse().getId()))).toList(),
                path.getEvidenceSource(),
                parseGuidance(path.getGuidanceJson()));
    }

    private CourseRecommendationItemResponse toItemResponse(CourseRecommendationItem item, CourseEnrollment enrollment) {
        Course course = item.getCourse();
        User teacher = course.getTeacher();
        return new CourseRecommendationItemResponse(
                item.getId(),
                course.getId(),
                course.getName(),
                course.getDescription(),
                course.getType() == null ? null : course.getType().name(),
                course.getLevel(),
                teacher == null ? null : teacher.getId(),
                teacher == null ? null : teacher.getFullName(),
                enrollment != null,
                enrollment == null || enrollment.getStatus() == null ? null : enrollment.getStatus().name(),
                item.getSequenceOrder(),
                item.getReason(),
                item.getScore());
    }

    private Map<Long, CourseEnrollment> enrollmentsByCourseId(User student) {
        return courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student).stream()
                .collect(Collectors.toMap(
                        enrollment -> enrollment.getCourse().getId(),
                        Function.identity(),
                        (first, ignored) -> first,
                        LinkedHashMap::new));
    }

    private boolean hasApprovedNonPlacementLesson(Course course) {
        return course.getTopics().stream()
                .flatMap(topic -> topic.getLessons().stream())
                .anyMatch(lesson -> lesson.getStatus() == ContentStatus.APPROVED && !lesson.isPlacementTest());
    }

    private AiCourseRecommendationRequest.CandidateCoursePayload toCandidatePayload(
            Course course, boolean enrolled, CourseCoverage coverage) {
        return new AiCourseRecommendationRequest.CandidateCoursePayload(
                course.getId(),
                course.getName(),
                course.getName(),
                course.getType() == null ? null : course.getType().name(),
                course.getLevel(),
                course.getDescription(),
                course.getTeacher() == null ? null : course.getTeacher().getFullName(),
                enrolled,
                coverage.skills(),
                coverage.skillLevels().stream()
                        .map(level -> new AiCourseRecommendationRequest.SkillLevelPayload(
                                level.skill(), level.cefrLevel()))
                        .toList(),
                coverage.topics(),
                coverage.knowledgePoints());
    }

    private String levelForScore(int scorePercent) {
        if (scorePercent >= 80) {
            return "B1";
        }
        if (scorePercent >= 60) {
            return "A2";
        }
        return "A1";
    }

    private int boundedMaxItems(GenerateCourseRecommendationsRequest request) {
        Integer requested = request == null ? null : request.maxItems();
        if (requested == null || requested <= 0) {
            return DEFAULT_MAX_ITEMS;
        }
        return Math.min(requested, MAX_ITEMS);
    }

    private void requireStudent(User user) {
        if (user == null || user.getRole() != UserRole.STUDENT) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Student access is required.");
        }
    }

    private String blankToDefaultReason(String reason) {
        return reason == null || reason.isBlank()
                ? "Recommended based on placement test results."
                : reason;
    }

    private String serializeWeaknesses(List<String> weaknesses) {
        try {
            return objectMapper.writeValueAsString(weaknesses == null ? List.of() : weaknesses);
        } catch (JacksonException ex) {
            return "[]";
        }
    }

    private String serializeGuidance(RecommendationGuidanceResponse guidance) {
        if (guidance == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(guidance);
        } catch (JacksonException ex) {
            return null;
        }
    }

    private RecommendationGuidanceResponse parseGuidance(String guidanceJson) {
        if (guidanceJson == null || guidanceJson.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(guidanceJson, RecommendationGuidanceResponse.class);
        } catch (JacksonException ex) {
            return null;
        }
    }

    private List<String> parseWeaknesses(String weaknessesJson) {
        if (weaknessesJson == null || weaknessesJson.isBlank()) {
            return List.of();
        }
        try {
            List<String> weaknesses = objectMapper.readValue(weaknessesJson, STRING_LIST_TYPE);
            return weaknesses == null ? List.of() : weaknesses;
        } catch (JacksonException ex) {
            return List.of();
        }
    }

    private <T> T readOnlyTransaction(TransactionCallbackSupplier<T> supplier) {
        if (transactionManager == null) {
            return supplier.get();
        }
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setReadOnly(true);
        return template.execute(status -> supplier.get());
    }

    private <T> T writeTransaction(TransactionCallbackSupplier<T> supplier) {
        if (transactionManager == null) {
            return supplier.get();
        }
        return new TransactionTemplate(transactionManager).execute(status -> supplier.get());
    }

    @FunctionalInterface
    private interface TransactionCallbackSupplier<T> {
        T get();
    }

    private record GenerateContext(
            RecommendationEvidence evidence,
            Map<Long, Course> candidates,
            Map<Long, CourseEnrollment> enrollmentsByCourseId,
            AiCourseRecommendationRequest aiRequest) {}
}
