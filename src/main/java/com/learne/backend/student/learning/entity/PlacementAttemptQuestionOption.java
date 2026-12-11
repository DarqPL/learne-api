package com.learne.backend.student.learning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Immutable snapshot of one active option for a placement attempt item.
 *
 * <p>{@code sourceOptionId} is kept for attribution only. The copied text and correctness flag are
 * what grading uses; source option edits or source deletion must not change an existing attempt.</p>
 */
@Entity
@Table(name = "placement_attempt_question_options")
public class PlacementAttemptQuestionOption {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "placement_attempt_question_id", nullable = false)
    private PlacementAttemptQuestion placementAttemptQuestion;

    @Column(name = "source_option_id")
    private Long sourceOptionId;

    @Column(name = "option_text", nullable = false, columnDefinition = "TEXT")
    private String optionText;

    @Column(name = "is_correct", nullable = false)
    private boolean correct;

    @Column(name = "order_index", nullable = false)
    private int orderIndex;

    public Long getId() { return id; }
    public PlacementAttemptQuestion getPlacementAttemptQuestion() { return placementAttemptQuestion; }
    public void setPlacementAttemptQuestion(PlacementAttemptQuestion placementAttemptQuestion) {
        this.placementAttemptQuestion = placementAttemptQuestion;
    }
    public Long getSourceOptionId() { return sourceOptionId; }
    public void setSourceOptionId(Long sourceOptionId) { this.sourceOptionId = sourceOptionId; }
    public String getOptionText() { return optionText; }
    public void setOptionText(String optionText) { this.optionText = optionText; }
    public boolean isCorrect() { return correct; }
    public void setCorrect(boolean correct) { this.correct = correct; }
    public int getOrderIndex() { return orderIndex; }
    public void setOrderIndex(int orderIndex) { this.orderIndex = orderIndex; }
}
