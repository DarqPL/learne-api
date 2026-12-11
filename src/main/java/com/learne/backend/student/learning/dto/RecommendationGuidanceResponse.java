package com.learne.backend.student.learning.dto;

import java.util.List;

/**
 * Backend-owned guidance attached to a course recommendation response.
 *
 * <p>The text is derived only from validated assessment evidence and catalog coverage. It is
 * deliberately bounded and non-diagnostic: a skill that was not measured is reported as uncertain,
 * never as a weakness. Writing is always reported as {@code NOT_ASSESSED}.</p>
 */
public record RecommendationGuidanceResponse(
        String evidenceSource,
        List<String> strengths,
        List<String> improvementAreas,
        List<String> uncertaintyNotes,
        String practiceSuggestion,
        String writingStatus,
        boolean noMatchingCourse,
        String noMatchingCourseNotice
) {}
