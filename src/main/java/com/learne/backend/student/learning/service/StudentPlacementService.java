package com.learne.backend.student.learning.service;

import com.learne.backend.domain.auth.User;
import com.learne.backend.shared.api.ApiException;
import com.learne.backend.student.learning.dto.PlacementAttemptResponse;
import com.learne.backend.student.learning.dto.PlacementQuestionResponse;
import com.learne.backend.student.learning.dto.PlacementSkillStatResponse;
import com.learne.backend.student.learning.dto.PlacementStatusResponse;
import com.learne.backend.student.learning.dto.SubmitPlacementAnswerRequest;
import com.learne.backend.student.learning.dto.SubmitPlacementRequest;
import com.learne.backend.student.learning.dto.SubmitPlacementResponse;
import com.learne.backend.student.learning.dto.StudentQuizOptionResponse;
import com.learne.backend.student.learning.entity.PlacementAttempt;
import com.learne.backend.student.learning.entity.PlacementAttemptAnswer;
import com.learne.backend.student.learning.entity.PlacementAttemptQuestion;
import com.learne.backend.student.learning.entity.PlacementAttemptQuestionOption;
import com.learne.backend.student.learning.entity.PlacementPreference;
import com.learne.backend.student.learning.enums.PlacementAttemptStatus;
import com.learne.backend.student.learning.repository.PlacementAttemptAnswerRepository;
import com.learne.backend.student.learning.repository.PlacementAttemptQuestionRepository;
import com.learne.backend.student.learning.repository.PlacementAttemptRepository;
import com.learne.backend.student.learning.repository.PlacementPreferenceRepository;
import com.learne.backend.teacher.content.entity.Question;
import com.learne.backend.teacher.content.entity.QuestionOption;
import com.learne.backend.teacher.content.enums.CefrLevel;
import com.learne.backend.teacher.content.enums.ContentStatus;
import com.learne.backend.teacher.content.enums.QuestionType;
import com.learne.backend.teacher.content.enums.SkillType;
import com.learne.backend.teacher.content.repository.QuestionRepository;
import com.learne.backend.teacher.content.service.PlacementItemEligibility;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class StudentPlacementService {
    private static final int LEGACY_DURATION_SECONDS = 900;
    private static final int SKILL_LEVEL_DURATION_SECONDS = 2700;

    private final PlacementAttemptRepository placementAttemptRepository;
    private final PlacementAttemptAnswerRepository placementAttemptAnswerRepository;
    private final PlacementAttemptQuestionRepository placementAttemptQuestionRepository;
    private final PlacementPreferenceRepository placementPreferenceRepository;
    private final QuestionRepository questionRepository;
    private final RecommendationEvidenceBuilder recommendationEvidenceBuilder;
    private final TransactionTemplate transactionTemplate;

    public StudentPlacementService(PlacementAttemptRepository placementAttemptRepository,
                                   PlacementAttemptAnswerRepository placementAttemptAnswerRepository,
                                   PlacementAttemptQuestionRepository placementAttemptQuestionRepository,
                                   PlacementPreferenceRepository placementPreferenceRepository,
                                   QuestionRepository questionRepository,
                                   RecommendationEvidenceBuilder recommendationEvidenceBuilder,
                                   PlatformTransactionManager transactionManager) {
        this.placementAttemptRepository = placementAttemptRepository;
        this.placementAttemptAnswerRepository = placementAttemptAnswerRepository;
        this.placementAttemptQuestionRepository = placementAttemptQuestionRepository;
        this.placementPreferenceRepository = placementPreferenceRepository;
        this.questionRepository = questionRepository;
        this.recommendationEvidenceBuilder = recommendationEvidenceBuilder;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Transactional(readOnly = true)
    public PlacementStatusResponse status(User student) {
        boolean completed = placementAttemptRepository
                .findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED).stream()
                .max(Comparator.comparing(PlacementAttempt::getSubmittedAt,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(PlacementAttempt::getStartedAt))
                .isPresent();
        PlacementAttempt activeAttempt = placementAttemptRepository
                .findFirstByUserAndStatusOrderByStartedAtDesc(student, PlacementAttemptStatus.IN_PROGRESS)
                .filter(attempt -> !isExpired(attempt, Instant.now()))
                .orElse(null);
        boolean skipped = placementPreferenceRepository.findByUser(student)
                .map(preference -> preference.getSkippedAt() != null)
                .orElse(false);
        // Reuse the exact eligibility rule generation applies, so a qualified history-only student is
        // not told recommendations cannot be generated.
        boolean canGenerateRecommendations = completed
                || recommendationEvidenceBuilder.hasEligibleLearningHistory(student);
        String reason = canGenerateRecommendations ? null : skipped ? "PLACEMENT_SKIPPED" : "PLACEMENT_REQUIRED";
        return new PlacementStatusResponse(completed, activeAttempt == null ? null : activeAttempt.getId(), skipped,
                canGenerateRecommendations, reason);
    }

    @Transactional
    public PlacementStatusResponse skip(User student) {
        PlacementPreference preference = placementPreferenceRepository.findByUser(student).orElseGet(() -> {
            PlacementPreference created = new PlacementPreference();
            created.setUser(student);
            return created;
        });
        preference.setSkippedAt(Instant.now());
        placementPreferenceRepository.save(preference);
        return status(student);
    }

    @Transactional
    public PlacementAttemptResponse start(User student) {
        Instant now = Instant.now();
        PlacementAttempt activeAttempt = placementAttemptRepository
                .findFirstByUserAndStatusOrderByStartedAtDesc(student, PlacementAttemptStatus.IN_PROGRESS)
                .orElse(null);
        if (activeAttempt != null && !isExpired(activeAttempt, now)) {
            return toAttemptResponse(activeAttempt, now);
        }

        // Complete the quota preflight and selection before any attempt row exists. A cell with fewer
        // than three eligible items fails the whole start with no partial attempt persisted.
        List<CellSelection> selections = selectSkillLevelCells();

        if (activeAttempt != null) {
            activeAttempt.setStatus(PlacementAttemptStatus.EXPIRED);
            placementAttemptRepository.save(activeAttempt);
        }

        PlacementAttempt attempt = new PlacementAttempt();
        attempt.setUser(student);
        attempt.setFormatVersion(PlacementAttempt.FORMAT_VERSION_SKILL_LEVEL);
        attempt.setStatus(PlacementAttemptStatus.IN_PROGRESS);
        attempt.setStartedAt(now);
        attempt.setExpiresAt(now.plusSeconds(SKILL_LEVEL_DURATION_SECONDS));
        attempt.setScorePercent(0);
        attempt = placementAttemptRepository.save(attempt);

        List<PlacementAttemptQuestion> attemptQuestions = new ArrayList<>();
        int sequenceOrder = 1;
        for (CellSelection selection : selections) {
            for (PlacementItemEligibility.PlacementItemMetadata metadata : selection.items()) {
                attemptQuestions.add(PlacementAttemptSnapshotFactory.capture(attempt, metadata, sequenceOrder++));
            }
        }
        placementAttemptQuestionRepository.saveAll(attemptQuestions);
        return toAttemptResponse(attempt, now);
    }

    private List<CellSelection> selectSkillLevelCells() {
        // Attempt-scoped randomness: repeats across attempts are allowed and no set is guaranteed.
        Random random = new Random();
        Set<Long> selectedQuestionIds = new HashSet<>();
        List<CellSelection> selections = new ArrayList<>();
        for (SkillType skill : PlacementScoreProfileCalculator.ASSESSED_SKILLS) {
            for (CefrLevel level : CefrLevel.values()) {
                List<PlacementItemEligibility.PlacementItemMetadata> eligible = questionRepository
                        .findApprovedPlacementQuestionsForCell(skill, level,
                                PlacementItemEligibility.OBJECTIVE_QUESTION_TYPES, ContentStatus.APPROVED)
                        .stream()
                        .map(PlacementItemEligibility::findEligible)
                        .flatMap(java.util.Optional::stream)
                        .toList();
                if (eligible.size() < PlacementScoreProfileCalculator.ITEMS_PER_CELL) {
                    throw new ApiException(HttpStatus.BAD_REQUEST,
                            "Not enough eligible placement questions for " + skill + " " + level + ": "
                                    + eligible.size() + " available, "
                                    + PlacementScoreProfileCalculator.ITEMS_PER_CELL + " required.");
                }
                List<PlacementItemEligibility.PlacementItemMetadata> shuffled = new ArrayList<>(eligible);
                Collections.shuffle(shuffled, random);
                List<PlacementItemEligibility.PlacementItemMetadata> selected = new ArrayList<>(
                        shuffled.subList(0, PlacementScoreProfileCalculator.ITEMS_PER_CELL));
                selected.sort(Comparator
                        .comparingInt((PlacementItemEligibility.PlacementItemMetadata item) ->
                                item.question().getOrderIndex())
                        .thenComparing(item -> item.question().getId()));
                for (PlacementItemEligibility.PlacementItemMetadata item : selected) {
                    if (!selectedQuestionIds.add(item.question().getId())) {
                        throw new IllegalStateException("Placement selection produced a duplicate item.");
                    }
                }
                selections.add(new CellSelection(skill, level, selected));
            }
        }
        return selections;
    }

    @Transactional(readOnly = true)
    public PlacementAttemptResponse getAttempt(User student, Long attemptId) {
        PlacementAttempt attempt = placementAttemptRepository.findByIdAndUser(attemptId, student)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Placement attempt not found."));
        return toAttemptResponse(attempt, Instant.now());
    }

    public SubmitPlacementResponse submit(User student, Long attemptId, SubmitPlacementRequest request) {
        SubmitResult result = transactionTemplate.execute(status -> submitInTransaction(student, attemptId, request));
        if (result.expired()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Placement attempt has expired.");
        }
        return result.response();
    }

    private SubmitResult submitInTransaction(User student, Long attemptId, SubmitPlacementRequest request) {
        Instant now = Instant.now();
        PlacementAttempt attempt = placementAttemptRepository.findByIdAndUserForUpdate(attemptId, student)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Placement attempt not found."));
        if (attempt.getStatus() != PlacementAttemptStatus.IN_PROGRESS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Placement attempt is not in progress.");
        }
        int formatVersion = attempt.getFormatVersion();
        if (formatVersion != PlacementAttempt.FORMAT_VERSION_LEGACY
                && formatVersion != PlacementAttempt.FORMAT_VERSION_SKILL_LEVEL) {
            // Unknown future/corrupt formats fail closed before any grading assumes a shape.
            throw new ApiException(HttpStatus.BAD_REQUEST, "Placement attempt format is not supported.");
        }
        // Known versions pass the shape guard first so an expired v2 attempt expires instead of
        // being rejected as an unsupported format.
        if (isExpired(attempt, now)) {
            attempt.setStatus(PlacementAttemptStatus.EXPIRED);
            placementAttemptRepository.save(attempt);
            return new SubmitResult(null, true);
        }

        List<PlacementAttemptQuestion> attemptQuestions = placementAttemptQuestionRepository
                .findByPlacementAttemptOrderBySequenceOrderAsc(attempt);
        if (formatVersion == PlacementAttempt.FORMAT_VERSION_LEGACY) {
            return submitLegacy(attempt, attemptQuestions, request, now);
        }
        return submitSkillLevel(attempt, attemptQuestions, request, now);
    }

    private SubmitResult submitLegacy(PlacementAttempt attempt, List<PlacementAttemptQuestion> attemptQuestions,
                                      SubmitPlacementRequest request, Instant now) {
        Map<Long, PlacementAttemptQuestion> attemptQuestionsByQuestionId = attemptQuestions.stream()
                .collect(Collectors.toMap(item -> item.getQuestion().getId(), Function.identity()));
        Map<Long, SubmitPlacementAnswerRequest> answersByQuestionId = answersByQuestionId(request);
        for (Long questionId : answersByQuestionId.keySet()) {
            if (!attemptQuestionsByQuestionId.containsKey(questionId)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Question does not belong to this placement attempt.");
            }
        }

        List<PlacementAttemptAnswer> savedAnswers = new ArrayList<>();
        Map<String, SkillStat> statsBySkill = new LinkedHashMap<>();
        int correctCount = 0;
        for (PlacementAttemptQuestion attemptQuestion : attemptQuestions) {
            Question question = attemptQuestion.getQuestion();
            if (question.getType() == QuestionType.PRONUNCIATION) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Pronunciation questions are not supported for placement submit.");
            }
            SubmitPlacementAnswerRequest answerRequest = answersByQuestionId.get(question.getId());
            GradedAnswer graded = grade(question, answerRequest);
            if (graded.correct()) {
                correctCount++;
            }

            SkillStat stat = statsBySkill.computeIfAbsent(attemptQuestion.getSkill(), SkillStat::new);
            stat.totalCount++;
            if (graded.correct()) {
                stat.correctCount++;
            } else if (question.getKnowledgePoint() != null && !question.getKnowledgePoint().isBlank()) {
                stat.weakKnowledgePoints.add(question.getKnowledgePoint().trim());
            }

            PlacementAttemptAnswer answer = new PlacementAttemptAnswer();
            answer.setPlacementAttempt(attempt);
            answer.setQuestion(question);
            answer.setAnswerText(answerRequest == null ? null : answerRequest.answerText());
            answer.setSelectedOption(graded.selectedOption());
            answer.setSelectedOptionIdsJson(selectedOptionIdsJson(answerRequest));
            answer.setCorrect(graded.correct());
            answer.setScorePercent(graded.correct() ? 100 : 0);
            savedAnswers.add(answer);
        }

        int scorePercent = attemptQuestions.isEmpty() ? 0 : (int) Math.round((correctCount * 100.0) / attemptQuestions.size());
        placementAttemptAnswerRepository.saveAll(savedAnswers);
        attempt.setStatus(PlacementAttemptStatus.SUBMITTED);
        attempt.setSubmittedAt(now);
        attempt.setScorePercent(scorePercent);
        placementAttemptRepository.save(attempt);

        List<PlacementSkillStatResponse> skillStats = statsBySkill.entrySet().stream()
                // Legacy attempts could carry a Writing quota. Writing is NOT_ASSESSED in this
                // feature, so it must not be returned as a measured skill band.
                .filter(entry -> PlacementScoreProfileCalculator.ASSESSED_SKILLS.stream()
                        .anyMatch(skill -> skill.name().equals(entry.getKey())))
                .map(entry -> entry.getValue().toResponse()).toList();
        return new SubmitResult(new SubmitPlacementResponse(attempt.getId(), attempt.getFormatVersion(),
                attempt.getStatus().name(), scorePercent, skillStats, correctCount, attemptQuestions.size(),
                PlacementScoreProfileCalculator.WRITING_NOT_ASSESSED, List.of()), false);
    }

    private SubmitResult submitSkillLevel(PlacementAttempt attempt, List<PlacementAttemptQuestion> attemptQuestions,
                                          SubmitPlacementRequest request, Instant now) {
        Map<Long, PlacementAttemptQuestion> attemptQuestionsById = attemptQuestions.stream()
                .collect(Collectors.toMap(PlacementAttemptQuestion::getId, Function.identity()));
        Map<Long, SubmitPlacementAnswerRequest> answersByQuestionId = answersByQuestionId(request);
        for (Long questionId : answersByQuestionId.keySet()) {
            if (!attemptQuestionsById.containsKey(questionId)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Question does not belong to this placement attempt.");
            }
        }

        List<PlacementAttemptAnswer> savedAnswers = new ArrayList<>();
        for (PlacementAttemptQuestion attemptQuestion : attemptQuestions) {
            SubmitPlacementAnswerRequest answerRequest = answersByQuestionId.get(attemptQuestion.getId());
            GradedSnapshotAnswer graded = gradeSnapshot(attemptQuestion, answerRequest);

            PlacementAttemptAnswer answer = new PlacementAttemptAnswer();
            answer.setPlacementAttempt(attempt);
            answer.setQuestion(attemptQuestion.getQuestion());
            answer.setAnswerText(answerRequest == null ? null : answerRequest.answerText());
            answer.setSelectedOption(sourceOption(attemptQuestion, graded.selectedOption()));
            answer.setSelectedOptionIdsJson(snapshotOptionIdsJson(graded.selectedOption()));
            answer.setCorrect(graded.correct());
            answer.setScorePercent(graded.correct() ? 100 : 0);
            savedAnswers.add(answer);
        }
        placementAttemptAnswerRepository.saveAll(savedAnswers);

        PlacementScoreProfile profile = PlacementScoreProfileCalculator.calculate(attemptQuestions, savedAnswers);
        int scorePercent = attemptQuestions.isEmpty() ? 0
                : (int) Math.round((profile.totalCorrect() * 100.0) / attemptQuestions.size());
        attempt.setStatus(PlacementAttemptStatus.SUBMITTED);
        attempt.setSubmittedAt(now);
        attempt.setScorePercent(scorePercent);
        placementAttemptRepository.save(attempt);

        return new SubmitResult(new SubmitPlacementResponse(attempt.getId(), attempt.getFormatVersion(),
                attempt.getStatus().name(), scorePercent, List.of(), profile.totalCorrect(), profile.totalItems(),
                PlacementScoreProfileCalculator.WRITING_NOT_ASSESSED, profile.skills()), false);
    }

    private Map<Long, SubmitPlacementAnswerRequest> answersByQuestionId(SubmitPlacementRequest request) {
        Map<Long, SubmitPlacementAnswerRequest> answersByQuestionId = new LinkedHashMap<>();
        for (SubmitPlacementAnswerRequest answer : request.answers()) {
            if (answer == null || answer.questionId() == null || answersByQuestionId.put(answer.questionId(), answer) != null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Answer is required for every question.");
            }
            if (answer.selectedOptionIds() != null && !answer.selectedOptionIds().isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Multiple selected options are not supported for placement submit.");
            }
        }
        return answersByQuestionId;
    }

    private GradedAnswer grade(Question question, SubmitPlacementAnswerRequest answer) {
        if (usesOptionGrading(question)) {
            if (answer == null || answer.selectedOptionId() == null) {
                return new GradedAnswer(false, null);
            }
            QuestionOption selectedOption = question.getOptions().stream()
                    .filter(QuestionOption::isActive)
                    .filter(option -> option.getId().equals(answer.selectedOptionId()))
                    .findFirst()
                    .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Option does not belong to this question."));
            return new GradedAnswer(selectedOption.isCorrect(), selectedOption);
        }
        if (answer == null || answer.answerText() == null || answer.answerText().isBlank()) {
            return new GradedAnswer(false, null);
        }
        return new GradedAnswer(normalize(question.getCorrectAnswer()).equals(normalize(answer.answerText())), null);
    }

    private GradedSnapshotAnswer gradeSnapshot(PlacementAttemptQuestion attemptQuestion,
                                               SubmitPlacementAnswerRequest answer) {
        QuestionType questionType = attemptQuestion.getQuestionType();
        if (questionType == null) {
            throw new IllegalStateException(
                    "Placement attempt question " + attemptQuestion.getId() + " is missing its snapshot.");
        }
        if (questionType == QuestionType.MULTIPLE_CHOICE || questionType == QuestionType.TRUE_FALSE) {
            if (answer == null || answer.selectedOptionId() == null) {
                return new GradedSnapshotAnswer(false, null);
            }
            PlacementAttemptQuestionOption selectedOption = attemptQuestion.getOptions().stream()
                    .filter(option -> option.getId().equals(answer.selectedOptionId()))
                    .findFirst()
                    .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
                            "Option does not belong to this question."));
            return new GradedSnapshotAnswer(selectedOption.isCorrect(), selectedOption);
        }
        if (questionType != QuestionType.FILL_BLANK && questionType != QuestionType.WORD_ORDER) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Placement question type is not supported for objective grading.");
        }
        if (attemptQuestion.getCorrectAnswer() == null) {
            throw new IllegalStateException(
                    "Placement attempt question " + attemptQuestion.getId() + " is missing its answer snapshot.");
        }
        if (answer == null || answer.answerText() == null || answer.answerText().isBlank()) {
            return new GradedSnapshotAnswer(false, null);
        }
        return new GradedSnapshotAnswer(
                normalize(attemptQuestion.getCorrectAnswer()).equals(normalize(answer.answerText())), null);
    }

    /**
     * Persists source option identity in the legacy FK column only when the snapshot's source option
     * still exists. Snapshot option identity always goes into the JSON column so grading history is
     * reconstructable without pointing the FK at a snapshot row.
     */
    private QuestionOption sourceOption(PlacementAttemptQuestion attemptQuestion,
                                        PlacementAttemptQuestionOption snapshotOption) {
        if (snapshotOption == null || snapshotOption.getSourceOptionId() == null
                || attemptQuestion.getQuestion() == null) {
            return null;
        }
        Long sourceOptionId = snapshotOption.getSourceOptionId();
        return attemptQuestion.getQuestion().getOptions().stream()
                .filter(option -> option.getId().equals(sourceOptionId))
                .findFirst()
                .orElse(null);
    }

    private String snapshotOptionIdsJson(PlacementAttemptQuestionOption option) {
        if (option == null) {
            return null;
        }
        return "{\"snapshotOptionId\":" + option.getId()
                + ",\"sourceOptionId\":" + option.getSourceOptionId() + "}";
    }

    private boolean usesOptionGrading(Question question) {
        return question.getType() == QuestionType.MULTIPLE_CHOICE
                || (question.getType() == QuestionType.TRUE_FALSE && question.getOptions().stream().anyMatch(QuestionOption::isActive));
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase();
    }

    private String selectedOptionIdsJson(SubmitPlacementAnswerRequest answer) {
        if (answer == null || answer.selectedOptionIds() == null) {
            return null;
        }
        return answer.selectedOptionIds().stream()
                .map(String::valueOf)
                .collect(Collectors.joining(",", "[", "]"));
    }

    private boolean isExpired(PlacementAttempt attempt, Instant now) {
        return !attempt.getExpiresAt().isAfter(now);
    }

    private PlacementAttemptResponse toAttemptResponse(PlacementAttempt attempt, Instant now) {
        int formatVersion = attempt.getFormatVersion();
        if (formatVersion != PlacementAttempt.FORMAT_VERSION_LEGACY
                && formatVersion != PlacementAttempt.FORMAT_VERSION_SKILL_LEVEL) {
            // Never silently read an unknown format through the legacy shape.
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Placement attempt format is not supported.");
        }
        List<PlacementAttemptQuestion> questions = placementAttemptQuestionRepository
                .findByPlacementAttemptOrderBySequenceOrderAsc(attempt);
        long remainingSeconds = Math.max(0, Duration.between(now, attempt.getExpiresAt()).getSeconds());
        boolean snapshotFormat = formatVersion == PlacementAttempt.FORMAT_VERSION_SKILL_LEVEL;
        int durationSeconds = snapshotFormat ? SKILL_LEVEL_DURATION_SECONDS : LEGACY_DURATION_SECONDS;
        return new PlacementAttemptResponse(attempt.getId(), formatVersion, attempt.getStatus().name(),
                attempt.getStartedAt(), attempt.getExpiresAt(), remainingSeconds, durationSeconds,
                questions.stream().map(question -> toQuestionResponse(question, snapshotFormat)).toList());
    }

    private PlacementQuestionResponse toQuestionResponse(PlacementAttemptQuestion attemptQuestion,
                                                         boolean snapshotFormat) {
        if (snapshotFormat) {
            return snapshotQuestionResponse(attemptQuestion);
        }
        Question question = attemptQuestion.getQuestion();
        return new PlacementQuestionResponse(question.getId(), question.getType().name(), question.getQuestionText(),
                question.getKnowledgePoint(), attemptQuestion.getSkill(), null, attemptQuestion.getSequenceOrder(),
                null, null, question.getOptions().stream()
                        .filter(QuestionOption::isActive)
                        .sorted(Comparator.comparingInt(QuestionOption::getOrderIndex).thenComparing(QuestionOption::getId))
                        .map(StudentQuizOptionResponse::from)
                        .toList());
    }

    private PlacementQuestionResponse snapshotQuestionResponse(PlacementAttemptQuestion attemptQuestion) {
        if (attemptQuestion.getQuestionType() == null) {
            throw new IllegalStateException(
                    "Placement attempt question " + attemptQuestion.getId() + " is missing its snapshot.");
        }
        return new PlacementQuestionResponse(attemptQuestion.getId(), attemptQuestion.getQuestionType().name(),
                attemptQuestion.getQuestionText(), attemptQuestion.getKnowledgePoint(), attemptQuestion.getSkill(),
                attemptQuestion.getCefrLevel() == null ? null : attemptQuestion.getCefrLevel().name(),
                attemptQuestion.getSequenceOrder(), attemptQuestion.getListeningAudioUrl(),
                attemptQuestion.getListeningAudioPublicId(), attemptQuestion.getOptions().stream()
                        .map(option -> new StudentQuizOptionResponse(option.getId(), option.getOptionText(),
                                option.getOrderIndex()))
                        .toList());
    }

    private record CellSelection(SkillType skill, CefrLevel level,
                                 List<PlacementItemEligibility.PlacementItemMetadata> items) {}

    private record GradedAnswer(boolean correct, QuestionOption selectedOption) {}

    private record GradedSnapshotAnswer(boolean correct, PlacementAttemptQuestionOption selectedOption) {}

    private record SubmitResult(SubmitPlacementResponse response, boolean expired) {}

    private static class SkillStat {
        private final String skill;
        private int correctCount;
        private int totalCount;
        private final Set<String> weakKnowledgePoints = new LinkedHashSet<>();

        private SkillStat(String skill) {
            this.skill = skill;
        }

        private PlacementSkillStatResponse toResponse() {
            int scorePercent = totalCount == 0 ? 0 : (int) Math.round((correctCount * 100.0) / totalCount);
            return new PlacementSkillStatResponse(skill, correctCount, totalCount, scorePercent,
                    new ArrayList<>(weakKnowledgePoints));
        }
    }
}
