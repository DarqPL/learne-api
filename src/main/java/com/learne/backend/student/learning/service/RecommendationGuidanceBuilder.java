package com.learne.backend.student.learning.service;

import com.learne.backend.student.learning.dto.PlacementSkillProfileResponse;
import com.learne.backend.student.learning.dto.RecommendationGuidanceResponse;
import com.learne.backend.teacher.content.enums.CefrLevel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Builds the student-facing guidance from backend-validated evidence only.
 *
 * <p>No AI-authored text is used as an assessment fact. Lists are bounded and phrased as indicative
 * observations: skipped or absent items are uncertainty, never weaknesses. Writing is always
 * reported as {@code NOT_ASSESSED}.</p>
 */
@Component
public class RecommendationGuidanceBuilder {
    static final int MAX_STRENGTHS = 3;
    static final int MAX_IMPROVEMENT_AREAS = 3;
    static final int MAX_UNCERTAINTY_NOTES = 4;
    static final int MIN_MEASURED_ANSWERS = 2;
    static final int MAX_LABEL_LENGTH = 80;
    static final double STRENGTH_ACCURACY = 0.65;
    static final double IMPROVEMENT_ACCURACY = 0.5;

    private static final String WRITING_NOTE =
            "Writing was not assessed and is not used for these recommendations.";

    public RecommendationGuidanceResponse build(RecommendationEvidence evidence, boolean noMatch,
                                                boolean catalogHadCandidates) {
        if (evidence == null) {
            return new RecommendationGuidanceResponse(null, List.of(), List.of(),
                    List.of(WRITING_NOTE), fallbackPracticeSuggestion(noMatch),
                    PlacementScoreProfileCalculator.WRITING_NOT_ASSESSED, noMatch,
                    noMatch ? noMatchNotice(catalogHadCandidates) : null);
        }

        List<RecommendationEvidence.SkillAggregate> aggregates = evidence.skillAggregates() == null
                ? List.of()
                : evidence.skillAggregates();
        Map<String, PlacementSkillProfileResponse> profiles = skillProfiles(evidence);

        List<String> strengths = strengths(aggregates, profiles);
        List<String> improvementAreas = improvementAreas(evidence, aggregates, profiles);
        List<String> uncertaintyNotes = uncertaintyNotes(evidence, aggregates, profiles);

        return new RecommendationGuidanceResponse(
                evidence.evidenceSource(),
                strengths,
                improvementAreas,
                uncertaintyNotes,
                practiceSuggestion(evidence, aggregates, noMatch),
                PlacementScoreProfileCalculator.WRITING_NOT_ASSESSED,
                noMatch,
                noMatch ? noMatchNotice(catalogHadCandidates) : null);
    }

    private Map<String, PlacementSkillProfileResponse> skillProfiles(RecommendationEvidence evidence) {
        Map<String, PlacementSkillProfileResponse> profiles = new LinkedHashMap<>();
        RecommendationEvidence.PlacementAttemptEvidence placement = evidence.placement();
        if (placement == null || placement.profile() == null || placement.profile().skills() == null) {
            return profiles;
        }
        for (PlacementSkillProfileResponse profile : placement.profile().skills()) {
            if (profile != null && profile.skill() != null) {
                profiles.put(profile.skill(), profile);
            }
        }
        return profiles;
    }

    private List<String> strengths(List<RecommendationEvidence.SkillAggregate> aggregates,
                                   Map<String, PlacementSkillProfileResponse> profiles) {
        List<String> strengths = new ArrayList<>();
        for (RecommendationEvidence.SkillAggregate aggregate : aggregates) {
            if (strengths.size() >= MAX_STRENGTHS || !isUsableAggregate(aggregate)) {
                continue;
            }
            int answered = answeredCount(aggregate);
            if (answered < MIN_MEASURED_ANSWERS) {
                continue;
            }
            PlacementSkillProfileResponse profile = profiles.get(aggregate.skill());
            if (profile != null && isRealBand(profile.indicativeBand())
                    && PlacementScoreProfileCalculator.CONFIDENCE_HIGH.equals(profile.confidence())) {
                strengths.add(skillLabel(aggregate.skill()) + ": indicative " + profile.indicativeBand()
                        + " (" + aggregate.correctCount() + " of " + answered + " answered items correct).");
            } else if (accuracy(aggregate) >= STRENGTH_ACCURACY) {
                strengths.add(skillLabel(aggregate.skill()) + ": " + aggregate.correctCount()
                        + " of " + answered + " answers correct.");
            }
        }
        return List.copyOf(strengths);
    }

    private List<String> improvementAreas(RecommendationEvidence evidence,
                                          List<RecommendationEvidence.SkillAggregate> aggregates,
                                          Map<String, PlacementSkillProfileResponse> profiles) {
        List<String> improvements = new ArrayList<>();
        if (evidence.weakKnowledgePoints() != null) {
            for (String knowledgePoint : evidence.weakKnowledgePoints()) {
                if (improvements.size() >= MAX_IMPROVEMENT_AREAS) {
                    break;
                }
                if (knowledgePoint != null && !knowledgePoint.isBlank()) {
                    improvements.add("Review " + boundedLabel(knowledgePoint) + ".");
                }
            }
        }
        for (RecommendationEvidence.SkillAggregate aggregate : aggregates) {
            if (improvements.size() >= MAX_IMPROVEMENT_AREAS || !isUsableAggregate(aggregate)) {
                continue;
            }
            int answered = answeredCount(aggregate);
            if (answered < MIN_MEASURED_ANSWERS) {
                // An unanswered or sparse skill is uncertainty, not a measured weakness.
                continue;
            }
            PlacementSkillProfileResponse profile = profiles.get(aggregate.skill());
            if (accuracy(aggregate) < IMPROVEMENT_ACCURACY) {
                improvements.add(skillLabel(aggregate.skill()) + ": " + aggregate.correctCount()
                        + " of " + answered + " answered items correct; more practice is suggested.");
            } else if (profile != null
                    && PlacementScoreProfileCalculator.BAND_BELOW_A1.equals(profile.indicativeBand())) {
                improvements.add(skillLabel(aggregate.skill())
                        + ": the assessment did not reach the A1 threshold; more practice is suggested.");
            }
        }
        return List.copyOf(improvements);
    }

    private List<String> uncertaintyNotes(RecommendationEvidence evidence,
                                          List<RecommendationEvidence.SkillAggregate> aggregates,
                                          Map<String, PlacementSkillProfileResponse> profiles) {
        List<String> notes = new ArrayList<>();
        notes.add(WRITING_NOTE);

        RecommendationEvidence.PlacementAttemptEvidence placement = evidence.placement();
        if (RecommendationEvidence.SOURCE_LEARNING_HISTORY.equals(evidence.evidenceSource())) {
            notes.add("Evidence comes from completed learning history, not a placement test.");
        } else if (placement != null && placement.profile() == null) {
            notes.add("This placement used the earlier short format, so per-level detail is limited.");
        }

        boolean anyMeasured = false;
        for (RecommendationEvidence.SkillAggregate aggregate : aggregates) {
            if (!isUsableAggregate(aggregate)) {
                continue;
            }
            int answered = answeredCount(aggregate);
            int total = Math.max(answered, aggregate.totalCount());
            anyMeasured = anyMeasured || answered > 0;
            PlacementSkillProfileResponse profile = profiles.get(aggregate.skill());
            if (answered == 0) {
                notes.add(skillLabel(aggregate.skill())
                        + ": no items were answered, so this skill is not assessed.");
            } else if (answered < total) {
                notes.add(skillLabel(aggregate.skill()) + ": " + (total - answered)
                        + " item(s) were skipped; skipped items are not treated as weaknesses.");
            }
            if (profile != null
                    && PlacementScoreProfileCalculator.CONFIDENCE_LOW.equals(profile.confidence())) {
                notes.add(skillLabel(aggregate.skill())
                        + ": the level estimate is low-confidence because results varied across levels.");
            } else if (profile != null && PlacementScoreProfileCalculator.BAND_INSUFFICIENT_EVIDENCE
                    .equals(profile.indicativeBand())) {
                notes.add(skillLabel(aggregate.skill())
                        + ": there is not enough evidence for a level estimate.");
            }
        }
        if (!anyMeasured) {
            notes.add("No skill had enough answered evidence for a level estimate.");
        }
        return bounded(notes);
    }

    private String practiceSuggestion(RecommendationEvidence evidence,
                                      List<RecommendationEvidence.SkillAggregate> aggregates,
                                      boolean noMatch) {
        String knowledgePoint = evidence.weakKnowledgePoints() == null
                ? null
                : evidence.weakKnowledgePoints().stream()
                        .filter(point -> point != null && !point.isBlank())
                        .findFirst()
                        .orElse(null);
        String focusSkill = aggregates.stream()
                .filter(this::isUsableAggregate)
                .filter(aggregate -> answeredCount(aggregate) >= MIN_MEASURED_ANSWERS
                        && accuracy(aggregate) < IMPROVEMENT_ACCURACY)
                .map(aggregate -> skillLabel(aggregate.skill()))
                .findFirst()
                .orElse(null);

        if (knowledgePoint != null) {
            return noMatch
                    ? "Try a short practice activity on " + boundedLabel(knowledgePoint)
                            + ", then generate recommendations again when you are ready."
                    : "Begin with the first recommended course, and use a short practice activity on "
                            + boundedLabel(knowledgePoint) + " as a warm-up.";
        }
        if (focusSkill != null) {
            return noMatch
                    ? "Try a short " + focusSkill
                            + " practice activity, then generate recommendations again when you are ready."
                    : "Begin with the first recommended course, and review " + focusSkill
                            + " with a short practice activity as you start.";
        }
        if (aggregates.stream().anyMatch(aggregate -> aggregate != null && answeredCount(aggregate) > 0)) {
            return noMatch
                    ? "Try a short practice activity in one of your assessed skills, then generate "
                            + "recommendations again when you are ready."
                    : "Begin with the first recommended course at a steady pace and keep practising regularly.";
        }
        return fallbackPracticeSuggestion(noMatch);
    }

    private String fallbackPracticeSuggestion(boolean noMatch) {
        if (noMatch) {
            return "Complete a placement assessment or a lesson quiz so recommendations can be based on "
                    + "measured evidence.";
        }
        return "Begin with the first recommended course at a steady pace and keep practising regularly.";
    }

    private String noMatchNotice(boolean catalogHadCandidates) {
        if (catalogHadCandidates) {
            return "No matching course is currently available for your assessed profile. "
                    + "Your existing recommendation path, if any, has not been changed.";
        }
        return "No approved course is currently available that matches your assessed profile. "
                + "Your existing recommendation path, if any, has not been changed.";
    }

    private List<String> bounded(List<String> notes) {
        return List.copyOf(notes.subList(0, Math.min(notes.size(), MAX_UNCERTAINTY_NOTES)));
    }

    private boolean isUsableAggregate(RecommendationEvidence.SkillAggregate aggregate) {
        return aggregate != null
                && aggregate.skill() != null
                && !aggregate.skill().isBlank()
                && PlacementScoreProfileCalculator.ASSESSED_SKILLS.stream()
                        .anyMatch(skill -> skill.name().equals(aggregate.skill()));
    }

    private int answeredCount(RecommendationEvidence.SkillAggregate aggregate) {
        return Math.max(0, Math.min(aggregate.answeredCount(), aggregate.totalCount()));
    }

    private double accuracy(RecommendationEvidence.SkillAggregate aggregate) {
        int answered = answeredCount(aggregate);
        return answered == 0 ? 0 : (double) Math.min(aggregate.correctCount(), answered) / answered;
    }

    private boolean isRealBand(String band) {
        if (band == null || band.isBlank()) {
            return false;
        }
        try {
            CefrLevel.valueOf(band);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private String skillLabel(String skill) {
        String normalized = skill.toLowerCase(Locale.ROOT);
        return Character.toUpperCase(normalized.charAt(0)) + normalized.substring(1);
    }

    private String boundedLabel(String label) {
        String trimmed = label.trim();
        if (trimmed.endsWith(".")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed.length() <= MAX_LABEL_LENGTH ? trimmed : trimmed.substring(0, MAX_LABEL_LENGTH) + "...";
    }
}
