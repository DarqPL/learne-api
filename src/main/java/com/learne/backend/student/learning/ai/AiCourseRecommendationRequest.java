package com.learne.backend.student.learning.ai;

import java.util.List;

/**
 * Bounded aggregate evidence and candidate summaries sent to the AI ranking service.
 *
 * <p>The payload never contains the student database id, email address, or raw answer text. A
 * per-request {@code correlationId} replaces the stable student identifier and has no cross-request
 * meaning. Field names are kept stable; new evidence fields are appended additively.</p>
 *
 * <p><strong>Rollout order.</strong> The AI service validates this payload with an exact-shape
 * contract: every listed field is required, unknown fields are rejected, and list sizes are capped
 * (for example 20 weak knowledge points per list). The backend and AI service must therefore be
 * deployed together, or the AI service must first accept both the previous and new shapes for a
 * transitional window. Do not roll either side alone: a backend-first rollout sends fields an older
 * exact-shape validator rejects, and an AI-first rollout rejects the older backend's missing
 * fields. Any change to this record, including adding a field, is a cross-service contract change
 * that must update {@code ai-service} validation and its tests in the same release.</p>
 */
public record AiCourseRecommendationRequest(
        StudentPayload student,
        AssessmentSummaryPayload assessmentSummary,
        List<SkillStatPayload> skillStats,
        LearningHistoryPayload learningHistory,
        List<CandidateCoursePayload> candidateCourses,
        ConstraintPayload constraints,
        String evidenceSource,
        String writingStatus,
        List<SkillProfilePayload> skillProfiles) {

    public record StudentPayload(String correlationId, String level) {}

    public record AssessmentSummaryPayload(
            Long assessmentId,
            String level,
            Integer scorePercent,
            String completedAt,
            Integer totalCorrect,
            Integer totalItems) {}

    public record SkillStatPayload(
            String skill,
            Integer scorePercent,
            Integer attempts,
            List<String> weakKnowledgePoints,
            Integer correctCount,
            Integer totalCount) {}

    public record SkillProfilePayload(
            String skill,
            String indicativeBand,
            String confidence,
            int correctCount,
            int totalCount,
            List<String> weakKnowledgePoints,
            List<SkillCellPayload> cells) {}

    public record SkillCellPayload(
            String skill,
            String cefrLevel,
            int correctCount,
            int totalCount,
            boolean passed,
            int answeredCount) {}

    public record LearningHistoryPayload(
            List<Long> recentCourseIds,
            List<String> recentLessonTitles,
            List<String> weaknesses,
            List<RecentCoursePayload> recentCourses) {}

    public record RecentCoursePayload(Long courseId, String title, String level) {}

    /**
     * Bounded structured coverage from approved, non-placement course content. {@code skills} lists
     * the approved skills; {@code skillLevels} lists only paired skills with a valid CEFR level.
     * Topics and knowledge points are bounded summaries, never question bodies or answer keys.
     */
    public record CandidateCoursePayload(
            Long courseId,
            String title,
            String name,
            String type,
            String level,
            String description,
            String teacherName,
            boolean enrolled,
            List<String> skills,
            List<SkillLevelPayload> skillLevels,
            List<String> topics,
            List<String> knowledgePoints) {}

    public record SkillLevelPayload(String skill, String cefrLevel) {}

    public record ConstraintPayload(Integer maxItems, List<Long> allowedCourseIds) {}
}
