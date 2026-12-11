package com.learne.backend.student.learning.service;

import java.util.List;

/**
 * Backend-owned recommendation evidence.
 *
 * <p>The evidence is either the latest submitted placement attempt or bounded aggregate learning
 * history. It never carries raw answer text, email addresses, or a stable student identifier; the AI
 * request layer adds a per-request correlation id instead.</p>
 */
public record RecommendationEvidence(
        String evidenceSource,
        PlacementAttemptEvidence placement,
        List<SkillAggregate> skillAggregates,
        List<RecentCourseEvidence> recentCourses,
        List<String> recentLessonTitles,
        List<String> weakKnowledgePoints
) {
    public static final String SOURCE_PLACEMENT = "PLACEMENT";
    public static final String SOURCE_LEARNING_HISTORY = "LEARNING_HISTORY";

    public record PlacementAttemptEvidence(
            Long attemptId,
            int formatVersion,
            Integer scorePercent,
            String completedAt,
            PlacementScoreProfile profile
    ) {}

    public record SkillAggregate(
            String skill,
            int correctCount,
            int totalCount,
            int answeredCount,
            List<String> weakKnowledgePoints
    ) {}

    public record RecentCourseEvidence(Long courseId, String title, String level) {}
}
