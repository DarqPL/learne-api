package com.learne.backend.student.learning.service;

import com.learne.backend.student.learning.dto.PlacementSkillProfileResponse;
import java.util.List;

/**
 * Server-owned aggregate of a graded version 2 placement attempt.
 *
 * <p>Task 4 evidence construction can reuse this instead of re-deriving bands from answers. It is
 * built only from attempt snapshots, never from live source questions.</p>
 */
public record PlacementScoreProfile(
        int totalCorrect,
        int totalItems,
        List<PlacementSkillProfileResponse> skills
) {}
