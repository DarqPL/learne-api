package com.learne.backend.student.learning.dto;

/**
 * Raw objective result for one skill/CEFR-level cell of a skill-level placement attempt.
 *
 * <p>{@code passed} is the MVP 2-of-3 heuristic. It is not a calibrated CEFR decision.
 * {@code totalCount} includes skipped items, while {@code answeredCount} counts only items with a
 * persisted response. A cell is a demonstrated weakness only when
 * {@code answeredCount > correctCount}.</p>
 */
public record PlacementCellResultResponse(
        String skill,
        String cefrLevel,
        int correctCount,
        int totalCount,
        boolean passed,
        int answeredCount
) {}
