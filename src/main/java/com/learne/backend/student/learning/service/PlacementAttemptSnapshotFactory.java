package com.learne.backend.student.learning.service;

import com.learne.backend.student.learning.entity.PlacementAttempt;
import com.learne.backend.student.learning.entity.PlacementAttemptQuestion;
import com.learne.backend.student.learning.entity.PlacementAttemptQuestionOption;
import com.learne.backend.teacher.content.entity.Question;
import com.learne.backend.teacher.content.entity.QuestionOption;
import com.learne.backend.teacher.content.service.PlacementItemEligibility;
import java.util.Comparator;
import java.util.List;

/**
 * Copies an eligible placement item into an attempt-owned snapshot.
 *
 * <p>The snapshot keeps only what display and grading need. The source question entity (which carries
 * answer keys and explanations) is never handed to student-facing DTOs.</p>
 */
public final class PlacementAttemptSnapshotFactory {
    private PlacementAttemptSnapshotFactory() {
    }

    public static PlacementAttemptQuestion capture(PlacementAttempt attempt,
                                                   PlacementItemEligibility.PlacementItemMetadata metadata,
                                                   int sequenceOrder) {
        Question source = metadata.question();
        PlacementAttemptQuestion snapshot = new PlacementAttemptQuestion();
        snapshot.setPlacementAttempt(attempt);
        snapshot.setQuestion(source);
        snapshot.setSequenceOrder(sequenceOrder);
        snapshot.setSkill(metadata.skill().name());
        snapshot.setCefrLevel(metadata.level());
        snapshot.setKnowledgePoint(metadata.knowledgePoint());
        snapshot.setQuestionType(metadata.questionType());
        snapshot.setQuestionText(source.getQuestionText());
        snapshot.setCorrectAnswer(source.getCorrectAnswer());
        snapshot.setListeningAudioUrl(metadata.listeningAudioUrl());
        snapshot.setListeningAudioPublicId(metadata.listeningAudioPublicId());
        List<QuestionOption> orderedOptions = source.getOptions().stream()
                .filter(QuestionOption::isActive)
                .sorted(Comparator.comparingInt(QuestionOption::getOrderIndex).thenComparing(QuestionOption::getId))
                .toList();
        for (int index = 0; index < orderedOptions.size(); index++) {
            // Source authors may leave duplicate order_index values (nullable authoring field). The
            // snapshot owns display order, so assign a dense 1..n order after the stable source sort.
            snapshot.getOptions().add(snapshotOption(snapshot, orderedOptions.get(index), index + 1));
        }
        return snapshot;
    }

    private static PlacementAttemptQuestionOption snapshotOption(PlacementAttemptQuestion snapshot,
                                                                 QuestionOption source, int displayOrder) {
        PlacementAttemptQuestionOption option = new PlacementAttemptQuestionOption();
        option.setPlacementAttemptQuestion(snapshot);
        option.setSourceOptionId(source.getId());
        option.setOptionText(source.getOptionText());
        option.setCorrect(source.isCorrect());
        option.setOrderIndex(displayOrder);
        return option;
    }
}
