package com.learne.backend.student.learning.dto;

import java.util.List;

/**
 * Placement submission result.
 *
 * <p>Version 1 attempts keep the legacy {@code scorePercent}/{@code skillStats} shape. Version 2
 * attempts report raw totals plus per-skill/per-level profiles; {@code scorePercent} is retained for
 * display continuity but must not be used as a single overall CEFR score.</p>
 */
public record SubmitPlacementResponse(
        Long attemptId,
        int formatVersion,
        String status,
        int scorePercent,
        List<PlacementSkillStatResponse> skillStats,
        int totalCorrect,
        int totalItems,
        String writingStatus,
        List<PlacementSkillProfileResponse> skillProfiles
) {}
