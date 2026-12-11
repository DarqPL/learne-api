package com.learne.backend.student.learning.entity;

import com.learne.backend.teacher.content.entity.Question;
import com.learne.backend.teacher.content.enums.CefrLevel;
import com.learne.backend.teacher.content.enums.QuestionType;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;

/**
 * One item of a placement attempt.
 *
 * <p>Version 2 attempts copy the values needed to display and grade the item. The copied fields and
 * {@link PlacementAttemptQuestionOption} rows are immutable for the life of the attempt: later source
 * edits or approval changes do not alter them. Answer keys, option correctness, and listening
 * references stay server-side and must never be serialized into student DTOs.</p>
 */
@Entity
@Table(name = "placement_attempt_questions")
public class PlacementAttemptQuestion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "placement_attempt_id", nullable = false)
    private PlacementAttempt placementAttempt;

    /** Source attribution only. Display and grading for version 2 read the snapshot fields below. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "sequence_order", nullable = false)
    private int sequenceOrder;

    @Column(nullable = false, length = 50)
    private String skill;

    @Enumerated(EnumType.STRING)
    @Column(name = "question_type_snapshot", length = 50)
    private QuestionType questionType;

    @Column(name = "question_text_snapshot", columnDefinition = "TEXT")
    private String questionText;

    @Enumerated(EnumType.STRING)
    @Column(name = "cefr_level_snapshot", length = 10)
    private CefrLevel cefrLevel;

    @Column(name = "knowledge_point_snapshot", length = 255)
    private String knowledgePoint;

    @Column(name = "correct_answer_snapshot", length = 1024)
    private String correctAnswer;

    @Column(name = "listening_audio_url_snapshot", length = 1024)
    private String listeningAudioUrl;

    @Column(name = "listening_audio_public_id_snapshot", length = 255)
    private String listeningAudioPublicId;

    @OneToMany(mappedBy = "placementAttemptQuestion", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orderIndex ASC, id ASC")
    private List<PlacementAttemptQuestionOption> options = new ArrayList<>();

    public Long getId() { return id; }
    public PlacementAttempt getPlacementAttempt() { return placementAttempt; }
    public void setPlacementAttempt(PlacementAttempt placementAttempt) { this.placementAttempt = placementAttempt; }
    public Question getQuestion() { return question; }
    public void setQuestion(Question question) { this.question = question; }
    public int getSequenceOrder() { return sequenceOrder; }
    public void setSequenceOrder(int sequenceOrder) { this.sequenceOrder = sequenceOrder; }
    public String getSkill() { return skill; }
    public void setSkill(String skill) { this.skill = skill; }
    public QuestionType getQuestionType() { return questionType; }
    public void setQuestionType(QuestionType questionType) { this.questionType = questionType; }
    public String getQuestionText() { return questionText; }
    public void setQuestionText(String questionText) { this.questionText = questionText; }
    public CefrLevel getCefrLevel() { return cefrLevel; }
    public void setCefrLevel(CefrLevel cefrLevel) { this.cefrLevel = cefrLevel; }
    public String getKnowledgePoint() { return knowledgePoint; }
    public void setKnowledgePoint(String knowledgePoint) { this.knowledgePoint = knowledgePoint; }
    public String getCorrectAnswer() { return correctAnswer; }
    public void setCorrectAnswer(String correctAnswer) { this.correctAnswer = correctAnswer; }
    public String getListeningAudioUrl() { return listeningAudioUrl; }
    public void setListeningAudioUrl(String listeningAudioUrl) { this.listeningAudioUrl = listeningAudioUrl; }
    public String getListeningAudioPublicId() { return listeningAudioPublicId; }
    public void setListeningAudioPublicId(String listeningAudioPublicId) {
        this.listeningAudioPublicId = listeningAudioPublicId;
    }
    public List<PlacementAttemptQuestionOption> getOptions() { return options; }
}
