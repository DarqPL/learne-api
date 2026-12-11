package com.learne.backend.student.learning.service;

import com.learne.backend.student.learning.dto.PlacementCellResultResponse;
import com.learne.backend.student.learning.dto.PlacementSkillProfileResponse;
import com.learne.backend.student.learning.entity.PlacementAttemptAnswer;
import com.learne.backend.student.learning.entity.PlacementAttemptQuestion;
import com.learne.backend.teacher.content.enums.CefrLevel;
import com.learne.backend.teacher.content.enums.SkillType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Computes the indicative version 2 placement profile from immutable attempt snapshots.
 *
 * <p>Scoring rules (MVP heuristics, not validated CEFR calibration):</p>
 * <ul>
 *   <li>Each of the 24 skill/level cells is graded out of three objective items.</li>
 *   <li>A cell passes at 2/3 or 3/3.</li>
 *   <li>A skill's band is the highest level in the contiguous sequence starting at A1 where every
 *       cell passes. A later pass after an earlier fail does not advance the band and marks
 *       {@code LOW} confidence.</li>
 *   <li>A failed A1 cell yields {@code BELOW_A1_OR_INSUFFICIENT_EVIDENCE}.</li>
 *   <li>An absent or incomplete required cell yields {@code INSUFFICIENT_EVIDENCE} (never zero).</li>
 * </ul>
 */
public final class PlacementScoreProfileCalculator {
    public static final int ITEMS_PER_CELL = 3;
    public static final int PASS_THRESHOLD_CORRECT = 2;

    public static final String BAND_BELOW_A1 = "BELOW_A1_OR_INSUFFICIENT_EVIDENCE";
    public static final String BAND_INSUFFICIENT_EVIDENCE = "INSUFFICIENT_EVIDENCE";
    public static final String CONFIDENCE_HIGH = "HIGH";
    public static final String CONFIDENCE_LOW = "LOW";
    public static final String CONFIDENCE_INSUFFICIENT_EVIDENCE = "INSUFFICIENT_EVIDENCE";
    public static final String WRITING_NOT_ASSESSED = "NOT_ASSESSED";

    public static final List<SkillType> ASSESSED_SKILLS = List.of(
            SkillType.VOCABULARY, SkillType.GRAMMAR, SkillType.READING, SkillType.LISTENING);

    private PlacementScoreProfileCalculator() {
    }

    public static PlacementScoreProfile calculate(List<PlacementAttemptQuestion> questions,
                                                  List<PlacementAttemptAnswer> answers) {
        Map<Long, PlacementAttemptAnswer> answersBySourceQuestionId = answers.stream()
                .filter(answer -> answer.getQuestion() != null && answer.getQuestion().getId() != null)
                .collect(Collectors.toMap(answer -> answer.getQuestion().getId(), Function.identity(),
                        (first, ignored) -> first));

        Map<String, CellAccumulator> cells = new LinkedHashMap<>();
        Map<SkillType, Set<String>> weakPointsBySkill = new LinkedHashMap<>();
        for (SkillType skill : ASSESSED_SKILLS) {
            weakPointsBySkill.put(skill, new LinkedHashSet<>());
            for (CefrLevel level : CefrLevel.values()) {
                cells.put(cellKey(skill, level), new CellAccumulator());
            }
        }

        for (PlacementAttemptQuestion question : questions) {
            SkillType skill = parseSkill(question.getSkill());
            if (skill == null || question.getCefrLevel() == null) {
                // A malformed snapshot cannot be attributed to a cell. The missing cell is reported as
                // insufficient evidence instead of being silently counted as a zero.
                continue;
            }
            CellAccumulator cell = cells.get(cellKey(skill, question.getCefrLevel()));
            if (cell == null) {
                continue;
            }
            cell.totalCount++;
            PlacementAttemptAnswer answer = answersBySourceQuestionId.get(
                    question.getQuestion() == null ? null : question.getQuestion().getId());
            if (!isAnswered(answer)) {
                // A skipped item is graded incorrect, but it is not evidence of a demonstrated
                // weakness. Report the raw zero count without attributing its topic.
                continue;
            }
            cell.answeredCount++;
            if (answer.isCorrect()) {
                cell.correctCount++;
            } else if (question.getKnowledgePoint() != null && !question.getKnowledgePoint().isBlank()) {
                weakPointsBySkill.get(skill).add(question.getKnowledgePoint().trim());
            }
        }

        List<PlacementSkillProfileResponse> profiles = new ArrayList<>();
        for (SkillType skill : ASSESSED_SKILLS) {
            profiles.add(profile(skill, cells, weakPointsBySkill.get(skill)));
        }
        int totalCorrect = cells.values().stream().mapToInt(cell -> cell.correctCount).sum();
        return new PlacementScoreProfile(totalCorrect, questions.size(), profiles);
    }

    private static PlacementSkillProfileResponse profile(SkillType skill, Map<String, CellAccumulator> cells,
                                                          Set<String> weakKnowledgePoints) {
        List<PlacementCellResultResponse> cellResults = new ArrayList<>();
        boolean incomplete = false;
        int correctCount = 0;
        int totalCount = 0;
        for (CefrLevel level : CefrLevel.values()) {
            CellAccumulator cell = cells.get(cellKey(skill, level));
            boolean complete = cell.totalCount == ITEMS_PER_CELL;
            boolean passed = complete && cell.correctCount >= PASS_THRESHOLD_CORRECT;
            incomplete = incomplete || !complete;
            correctCount += cell.correctCount;
            totalCount += cell.totalCount;
            cellResults.add(new PlacementCellResultResponse(skill.name(), level.name(), cell.correctCount,
                    cell.totalCount, passed, cell.answeredCount));
        }

        String band;
        String confidence;
        if (incomplete) {
            band = BAND_INSUFFICIENT_EVIDENCE;
            confidence = CONFIDENCE_INSUFFICIENT_EVIDENCE;
        } else {
            int bandIndex = -1;
            boolean stopped = false;
            boolean nonMonotonic = false;
            for (int index = 0; index < CefrLevel.values().length; index++) {
                PlacementCellResultResponse cell = cellResults.get(index);
                if (!stopped) {
                    if (cell.passed()) {
                        bandIndex = index;
                    } else {
                        stopped = true;
                    }
                } else if (cell.passed()) {
                    nonMonotonic = true;
                }
            }
            band = bandIndex < 0 ? BAND_BELOW_A1 : CefrLevel.values()[bandIndex].name();
            confidence = nonMonotonic ? CONFIDENCE_LOW : CONFIDENCE_HIGH;
        }
        return new PlacementSkillProfileResponse(skill.name(), band, confidence, correctCount, totalCount,
                List.copyOf(cellResults), List.copyOf(weakKnowledgePoints));
    }

    /**
     * Unanswered rows are graded incorrect by the submit flow, but a missing selection or text is not
     * a demonstrated weakness. The persisted answer marker distinguishes skipped from wrong.
     */
    private static boolean isAnswered(PlacementAttemptAnswer answer) {
        return answer != null
                && (answer.getSelectedOption() != null
                || (answer.getSelectedOptionIdsJson() != null && !answer.getSelectedOptionIdsJson().isBlank())
                || (answer.getAnswerText() != null && !answer.getAnswerText().isBlank()));
    }

    private static SkillType parseSkill(String skill) {
        if (skill == null || skill.isBlank()) {
            return null;
        }
        try {
            return SkillType.valueOf(skill);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static String cellKey(SkillType skill, CefrLevel level) {
        return skill.name() + "|" + level.name();
    }

    private static final class CellAccumulator {
        private int correctCount;
        private int totalCount;
        private int answeredCount;
    }
}
