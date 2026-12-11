package com.learne.backend.student.learning.dto;

import java.util.List;

/**
 * Indicative skill profile for one assessed skill.
 *
 * <p>The band is the highest level reached by the contiguous A1-upward sequence of passing cells.
 * {@code confidence} is {@code HIGH}, {@code LOW} (non-monotonic evidence), or
 * {@code INSUFFICIENT_EVIDENCE} (a required cell is absent or incomplete). Raw per-cell counts are
 * always returned so downstream consumers can judge the evidence themselves.</p>
 */
public record PlacementSkillProfileResponse(
        String skill,
        String indicativeBand,
        String confidence,
        int correctCount,
        int totalCount,
        List<PlacementCellResultResponse> cells,
        List<String> weakKnowledgePoints
) {}
