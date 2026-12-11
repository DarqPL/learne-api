package com.learne.backend.student.learning.service;

import com.learne.backend.student.learning.dto.PlacementCellResultResponse;
import com.learne.backend.student.learning.dto.PlacementSkillProfileResponse;
import com.learne.backend.student.learning.repository.CourseRecommendationCoverageRow;
import com.learne.backend.teacher.content.enums.CefrLevel;
import com.learne.backend.teacher.content.enums.ContentStatus;
import com.learne.backend.teacher.content.enums.SkillType;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Deterministic, bounded selection of course recommendation candidates.
 *
 * <p>Eligibility is decided before this class runs: a candidate must be an approved, non-placement
 * course with at least one approved non-placement lesson. This class only ranks and caps the
 * eligible set, using structured coverage from approved content.</p>
 *
 * <p>Ranking is exactly:</p>
 * <ol>
 *   <li>number of demonstrated evidence gaps the course's approved skill/level coverage addresses,
 *       descending. A placement cell is a gap only when at least one answered item is wrong
 *       ({@code answeredCount > correctCount}); skipped-only or untouched cells are not gaps. Legacy
 *       placement and history aggregates already count only answered rows, so the same rule applies
 *       at skill level;</li>
 *   <li>number of knowledge-point/topic terms shared with the evidence weaknesses, descending;</li>
 *   <li>course id ascending.</li>
 * </ol>
 *
 * <p>Duplicate course ids are collapsed. At most {@value #MAX_CANDIDATES} candidates are returned;
 * a smaller eligible set is returned in full. Repository order is never used as the truncation
 * rule.</p>
 */
public final class CourseRecommendationCandidateSelector {
    public static final int MAX_CANDIDATES = 100;
    static final int MAX_SKILLS = 8;
    static final int MAX_SKILL_LEVELS = 24;
    static final int MAX_TOPICS = 10;
    static final int MAX_KNOWLEDGE_POINTS = 20;

    private CourseRecommendationCandidateSelector() {
    }

    public static List<SelectedCandidate> select(RecommendationEvidence evidence,
                                                  Collection<Long> eligibleCourseIds,
                                                  List<CourseRecommendationCoverageRow> coverageRows) {
        if (eligibleCourseIds == null || eligibleCourseIds.isEmpty()) {
            return List.of();
        }
        Map<Long, CoverageBuilder> builders = new LinkedHashMap<>();
        for (Long courseId : eligibleCourseIds) {
            if (courseId != null) {
                builders.putIfAbsent(courseId, new CoverageBuilder());
            }
        }
        if (coverageRows != null) {
            for (CourseRecommendationCoverageRow row : coverageRows) {
                if (row == null || row.getCourseId() == null) {
                    continue;
                }
                CoverageBuilder builder = builders.get(row.getCourseId());
                if (builder != null) {
                    builder.add(row);
                }
            }
        }

        Set<EvidenceGap> gaps = evidenceGaps(evidence);
        Set<String> weakTerms = normalizeTerms(evidence == null ? null : evidence.weakKnowledgePoints());

        Comparator<ScoredCandidate> ranking = Comparator
                .comparingInt(ScoredCandidate::addressedGaps).reversed()
                .thenComparing(Comparator.comparingInt(ScoredCandidate::knowledgePointOverlap).reversed())
                .thenComparing(ScoredCandidate::courseId);

        return builders.entrySet().stream()
                .map(entry -> {
                    CourseCoverage coverage = entry.getValue().build();
                    return new ScoredCandidate(
                            entry.getKey(),
                            coverage,
                            addressedGaps(gaps, coverage),
                            knowledgePointOverlap(weakTerms, coverage));
                })
                .sorted(ranking)
                .limit(MAX_CANDIDATES)
                .map(candidate -> new SelectedCandidate(candidate.courseId(), candidate.coverage()))
                .toList();
    }

    private static int addressedGaps(Set<EvidenceGap> gaps, CourseCoverage coverage) {
        int addressed = 0;
        for (EvidenceGap gap : gaps) {
            boolean covered = gap.cefrLevel() == null
                    ? coverage.coversSkill(gap.skill())
                    : coverage.coversLevel(gap.skill(), gap.cefrLevel());
            if (covered) {
                addressed++;
            }
        }
        return addressed;
    }

    private static int knowledgePointOverlap(Set<String> weakTerms, CourseCoverage coverage) {
        if (weakTerms.isEmpty()) {
            return 0;
        }
        Set<String> courseTerms = new LinkedHashSet<>();
        courseTerms.addAll(normalizeTerms(coverage.topics()));
        courseTerms.addAll(normalizeTerms(coverage.knowledgePoints()));
        int overlap = 0;
        for (String weakTerm : weakTerms) {
            if (courseTerms.contains(weakTerm)) {
                overlap++;
            }
        }
        return overlap;
    }

    private static Set<EvidenceGap> evidenceGaps(RecommendationEvidence evidence) {
        Set<EvidenceGap> gaps = new LinkedHashSet<>();
        if (evidence == null) {
            return gaps;
        }
        RecommendationEvidence.PlacementAttemptEvidence placement = evidence.placement();
        if (placement != null && placement.profile() != null) {
            for (PlacementSkillProfileResponse skill : placement.profile().skills()) {
                if (skill == null || skill.cells() == null) {
                    continue;
                }
                for (PlacementCellResultResponse cell : skill.cells()) {
                    // A skipped-only or untouched cell has no demonstrated weakness. Only an
                    // answered item that was wrong makes the cell a ranking-relevant gap.
                    if (cell == null || cell.answeredCount() <= cell.correctCount()) {
                        continue;
                    }
                    String skillName = normalizeSkill(cell.skill());
                    if (skillName != null) {
                        gaps.add(new EvidenceGap(skillName, normalizeLevel(cell.cefrLevel())));
                    }
                }
            }
            return gaps;
        }
        for (RecommendationEvidence.SkillAggregate aggregate : evidence.skillAggregates()) {
            if (aggregate == null) {
                continue;
            }
            String skillName = normalizeSkill(aggregate.skill());
            if (skillName == null) {
                continue;
            }
            // Legacy placement and history only count answered rows in totalCount, so this remains
            // "at least one answered item was wrong" without treating skipped evidence as a gap.
            boolean hasWeakness = aggregate.answeredCount() > aggregate.correctCount()
                    || (aggregate.weakKnowledgePoints() != null && !aggregate.weakKnowledgePoints().isEmpty());
            if (hasWeakness) {
                // Legacy placement and learning history have no reliable level cells. The gap is
                // attributed to the skill at any level.
                gaps.add(new EvidenceGap(skillName, null));
            }
        }
        return gaps;
    }

    private static Set<String> normalizeTerms(List<String> values) {
        Set<String> normalized = new LinkedHashSet<>();
        if (values == null) {
            return normalized;
        }
        for (String value : values) {
            String term = normalizeTerm(value);
            if (term != null) {
                normalized.add(term);
            }
        }
        return normalized;
    }

    private static String normalizeTerm(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizeSkill(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private static String normalizeLevel(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return CefrLevel.valueOf(value.trim().toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    public record SelectedCandidate(Long courseId, CourseCoverage coverage) {
    }

    public record CourseCoverage(
            List<String> skills,
            List<SkillLevelCoverage> skillLevels,
            List<String> topics,
            List<String> knowledgePoints) {

        boolean coversSkill(String skill) {
            return skills.contains(skill);
        }

        boolean coversLevel(String skill, String cefrLevel) {
            return skillLevels.contains(new SkillLevelCoverage(skill, cefrLevel));
        }
    }

    public record SkillLevelCoverage(String skill, String cefrLevel) {
    }

    private record EvidenceGap(String skill, String cefrLevel) {
    }

    private record ScoredCandidate(
            Long courseId,
            CourseCoverage coverage,
            int addressedGaps,
            int knowledgePointOverlap) {
    }

    private static final class CoverageBuilder {
        private final Set<String> skills = new TreeSet<>();
        private final Set<SkillLevelCoverage> skillLevels = new TreeSet<>(
                Comparator.comparing(SkillLevelCoverage::skill).thenComparing(SkillLevelCoverage::cefrLevel));
        private final Set<String> topics = new LinkedHashSet<>();
        private final Set<String> knowledgePoints = new LinkedHashSet<>();

        void add(CourseRecommendationCoverageRow row) {
            String topic = trimToNull(row.getTopicName());
            if (topic != null && topics.size() < MAX_TOPICS) {
                topics.add(topic);
            }

            SkillType lessonSkill = row.getLessonSkill();
            String courseLevel = normalizeLevel(row.getCourseLevel());
            if (lessonSkill != null) {
                skills.add(lessonSkill.name());
                if (courseLevel != null) {
                    skillLevels.add(new SkillLevelCoverage(lessonSkill.name(), courseLevel));
                }
            }
            if (row.getQuestionStatus() != ContentStatus.APPROVED) {
                return;
            }

            SkillType questionSkill = row.getQuestionSkill() == null ? lessonSkill : row.getQuestionSkill();
            if (questionSkill != null) {
                skills.add(questionSkill.name());
                String questionLevel = row.getQuestionCefrLevel() == null
                        ? courseLevel
                        : row.getQuestionCefrLevel().name();
                if (questionLevel != null) {
                    skillLevels.add(new SkillLevelCoverage(questionSkill.name(), questionLevel));
                }
            }
            String knowledgePoint = trimToNull(row.getKnowledgePoint());
            if (knowledgePoint != null && knowledgePoints.size() < MAX_KNOWLEDGE_POINTS) {
                knowledgePoints.add(knowledgePoint);
            }
        }

        CourseCoverage build() {
            return new CourseCoverage(
                    skills.stream().limit(MAX_SKILLS).toList(),
                    skillLevels.stream().limit(MAX_SKILL_LEVELS).toList(),
                    List.copyOf(topics),
                    List.copyOf(knowledgePoints));
        }
    }
}
