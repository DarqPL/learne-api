package com.learne.backend.student.learning.dto;

import java.time.Instant;
import java.util.List;

/**
 * Student-facing course route response.
 *
 * <p>Matched responses keep the persisted path id/timestamp/source. A no-match response is
 * response-only: {@code id} and {@code generatedAt} are null, {@code status} is {@code NO_MATCH},
 * {@code items} is empty, and no previous active path is changed. {@code evidenceSource} and
 * {@code guidance} are additive fields; historical paths read through the current endpoint may omit
 * them because that evidence was never persisted.</p>
 */
public record CourseRecommendationPathResponse(Long id, String status, Instant generatedAt,
        String source, List<String> weaknesses, List<CourseRecommendationItemResponse> items,
        String evidenceSource, RecommendationGuidanceResponse guidance) {}
