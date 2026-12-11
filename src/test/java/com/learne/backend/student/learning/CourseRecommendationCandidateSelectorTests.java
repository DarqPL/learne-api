package com.learne.backend.student.learning;

import static org.assertj.core.api.Assertions.assertThat;

import com.learne.backend.student.learning.dto.PlacementCellResultResponse;
import com.learne.backend.student.learning.dto.PlacementSkillProfileResponse;
import com.learne.backend.student.learning.repository.CourseRecommendationCoverageRow;
import com.learne.backend.student.learning.service.CourseRecommendationCandidateSelector;
import com.learne.backend.student.learning.service.CourseRecommendationCandidateSelector.SelectedCandidate;
import com.learne.backend.student.learning.service.PlacementScoreProfile;
import com.learne.backend.student.learning.service.RecommendationEvidence;
import com.learne.backend.teacher.content.enums.CefrLevel;
import com.learne.backend.teacher.content.enums.ContentStatus;
import com.learne.backend.teacher.content.enums.CourseType;
import com.learne.backend.teacher.content.enums.SkillType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CourseRecommendationCandidateSelectorTests {

    @Test
    void ranksByAddressedGapsThenKnowledgePointOverlapThenCourseIdAndDeduplicates() {
        Set<Long> eligible = Set.of(10L, 20L, 30L, 40L);
        List<CourseRecommendationCoverageRow> rows = List.of(
                row(40L, "present perfect", SkillType.GRAMMAR, CefrLevel.A1, ContentStatus.APPROVED),
                row(40L, "duplicate row", SkillType.GRAMMAR, CefrLevel.A1, ContentStatus.APPROVED),
                row(30L, "articles", SkillType.GRAMMAR, CefrLevel.A1, ContentStatus.APPROVED),
                row(20L, "scanning", SkillType.READING, CefrLevel.A2, ContentStatus.APPROVED));
        RecommendationEvidence evidence = placementEvidence(
                List.of("GRAMMAR:A1", "READING:A2"), List.of("present perfect"));

        List<SelectedCandidate> selected = CourseRecommendationCandidateSelector.select(evidence, eligible, rows);

        assertThat(selected)
                .extracting(SelectedCandidate::courseId)
                .containsExactly(40L, 20L, 30L, 10L);
    }

    @Test
    void historyEvidenceUsesWeakSkillWhenNoLevelCellsExist() {
        RecommendationEvidence evidence = historyEvidence(
                List.of(new RecommendationEvidence.SkillAggregate("GRAMMAR", 1, 3, 3, List.of("articles"))),
                List.of("articles"));
        List<CourseRecommendationCoverageRow> rows = List.of(
                row(5L, "articles", SkillType.GRAMMAR, CefrLevel.B1, ContentStatus.APPROVED),
                row(6L, "scanning", SkillType.READING, CefrLevel.B1, ContentStatus.APPROVED));

        List<SelectedCandidate> selected = CourseRecommendationCandidateSelector.select(evidence, Set.of(5L, 6L), rows);

        assertThat(selected).extracting(SelectedCandidate::courseId).containsExactly(5L, 6L);
    }

    @Test
    void historyBranchStillTreatsDemonstratedWrongAnswersAsSkillGap() {
        RecommendationEvidence evidence = historyEvidence(
                List.of(new RecommendationEvidence.SkillAggregate("GRAMMAR", 1, 3, 3, List.of())),
                List.of());
        List<CourseRecommendationCoverageRow> rows = List.of(
                row(20L, "articles", SkillType.GRAMMAR, CefrLevel.A2, ContentStatus.APPROVED),
                row(10L, "scanning", SkillType.READING, CefrLevel.A2, ContentStatus.APPROVED));

        List<SelectedCandidate> selected = CourseRecommendationCandidateSelector.select(evidence, Set.of(10L, 20L), rows);

        assertThat(selected).extracting(SelectedCandidate::courseId).containsExactly(20L, 10L);
    }

    @Test
    void wrongAnsweredPlacementCellIsAnEvidenceGap() {
        RecommendationEvidence evidence = placementEvidenceWithCounts(
                Map.of("GRAMMAR:A1", new CellCounts(1, 3, 2, false)), List.of());
        List<CourseRecommendationCoverageRow> rows = List.of(
                row(20L, "articles", SkillType.GRAMMAR, CefrLevel.A1, ContentStatus.APPROVED));

        List<SelectedCandidate> selected = CourseRecommendationCandidateSelector.select(evidence, Set.of(10L, 20L), rows);

        assertThat(selected).extracting(SelectedCandidate::courseId).containsExactly(20L, 10L);
    }

    @Test
    void skippedOnlyPlacementCellIsNotAnEvidenceGap() {
        RecommendationEvidence evidence = placementEvidenceWithCounts(
                Map.of("GRAMMAR:A1", new CellCounts(0, 3, 0, false)), List.of());
        List<CourseRecommendationCoverageRow> rows = List.of(
                row(20L, "articles", SkillType.GRAMMAR, CefrLevel.A1, ContentStatus.APPROVED));

        List<SelectedCandidate> selected = CourseRecommendationCandidateSelector.select(evidence, Set.of(10L, 20L), rows);

        // Course 20 covers the skipped-only cell, but no answered item was wrong, so the gap is not
        // demonstrated and the stable course-id tie-break decides.
        assertThat(selected).extracting(SelectedCandidate::courseId).containsExactly(10L, 20L);
    }

    @Test
    void returnsEmptySelectionWhenNoCourseIsEligible() {
        RecommendationEvidence evidence = placementEvidence(List.of("GRAMMAR:A1"), List.of());

        assertThat(CourseRecommendationCandidateSelector.select(evidence, Set.of(), List.of())).isEmpty();
    }

    private static RecommendationEvidence placementEvidence(List<String> failedCells, List<String> weakKnowledgePoints) {
        Map<String, CellCounts> counts = new java.util.HashMap<>();
        for (String failedCell : failedCells) {
            counts.put(failedCell, new CellCounts(1, 3, 3, false));
        }
        return placementEvidenceWithCounts(counts, weakKnowledgePoints);
    }

    private static RecommendationEvidence placementEvidenceWithCounts(Map<String, CellCounts> counts,
            List<String> weakKnowledgePoints) {
        List<PlacementSkillProfileResponse> skills = new ArrayList<>();
        for (SkillType skill : List.of(SkillType.VOCABULARY, SkillType.GRAMMAR,
                SkillType.READING, SkillType.LISTENING)) {
            List<PlacementCellResultResponse> cells = new ArrayList<>();
            for (CefrLevel level : CefrLevel.values()) {
                CellCounts cellCounts = counts.getOrDefault(skill.name() + ":" + level.name(),
                        new CellCounts(3, 3, 3, true));
                cells.add(new PlacementCellResultResponse(
                        skill.name(),
                        level.name(),
                        cellCounts.correct(),
                        cellCounts.total(),
                        cellCounts.passed(),
                        cellCounts.answered()));
            }
            skills.add(new PlacementSkillProfileResponse(
                    skill.name(), "B2", "HIGH", 18, 18, cells, List.of()));
        }
        PlacementScoreProfile profile = new PlacementScoreProfile(72, 72, skills);
        return new RecommendationEvidence(
                RecommendationEvidence.SOURCE_PLACEMENT,
                new RecommendationEvidence.PlacementAttemptEvidence(
                        1L, 2, null, "2026-01-01T00:10:00Z", profile),
                List.of(),
                List.of(),
                List.of(),
                weakKnowledgePoints);
    }

    private record CellCounts(int correct, int total, int answered, boolean passed) {
    }

    private static RecommendationEvidence historyEvidence(
            List<RecommendationEvidence.SkillAggregate> aggregates, List<String> weakKnowledgePoints) {
        return new RecommendationEvidence(
                RecommendationEvidence.SOURCE_LEARNING_HISTORY,
                null,
                aggregates,
                List.of(),
                List.of(),
                weakKnowledgePoints);
    }

    private static CourseRecommendationCoverageRow row(Long courseId, String knowledgePoint, SkillType skill,
            CefrLevel level, ContentStatus questionStatus) {
        return new CourseRecommendationCoverageRow() {
            @Override
            public Long getCourseId() {
                return courseId;
            }

            @Override
            public String getCourseName() {
                return "Course " + courseId;
            }

            @Override
            public String getCourseDescription() {
                return "Description " + courseId;
            }

            @Override
            public CourseType getCourseType() {
                return CourseType.GRAMMAR;
            }

            @Override
            public String getCourseLevel() {
                return "A1";
            }

            @Override
            public String getTeacherName() {
                return "Teacher";
            }

            @Override
            public String getTopicName() {
                return "Topic " + courseId;
            }

            @Override
            public SkillType getLessonSkill() {
                return skill;
            }

            @Override
            public SkillType getQuestionSkill() {
                return skill;
            }

            @Override
            public CefrLevel getQuestionCefrLevel() {
                return level;
            }

            @Override
            public String getKnowledgePoint() {
                return knowledgePoint;
            }

            @Override
            public ContentStatus getQuestionStatus() {
                return questionStatus;
            }
        };
    }
}
