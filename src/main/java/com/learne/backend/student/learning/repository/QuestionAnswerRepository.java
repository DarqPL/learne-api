package com.learne.backend.student.learning.repository;

import com.learne.backend.domain.auth.User;
import com.learne.backend.student.learning.entity.QuestionAnswer;
import com.learne.backend.student.learning.entity.QuizAttempt;
import com.learne.backend.student.learning.enums.QuizAttemptStatus;
import com.learne.backend.teacher.content.enums.SkillType;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuestionAnswerRepository extends JpaRepository<QuestionAnswer, Long> {
    @Query(value = "select nextval('answer_event_order_seq')", nativeQuery = true)
    Long nextAnswerEventOrder();

    List<QuestionAnswer> findByQuizAttemptOrderByQuestionOrderIndexAscQuestionIdAsc(QuizAttempt quizAttempt);

    @Query("""
            select answer from QuestionAnswer answer
            join fetch answer.quizAttempt attempt
            join fetch answer.question question
            where attempt.user = :user
            order by answer.answerEventOrder desc
            """)
    List<QuestionAnswer> findByUserOrderByAnswerEventOrderDesc(@Param("user") User user);

    @Query("""
            select answer from QuestionAnswer answer
            join fetch answer.quizAttempt attempt
            join fetch attempt.lesson lesson
            join fetch answer.question question
            where attempt.user = :user
            order by attempt.submittedAt desc, answer.id desc
            """)
    List<QuestionAnswer> findRecentByUser(@Param("user") User user, Pageable pageable);

    /**
     * Distinct supported skills present among answered rows of submitted quiz attempts. The question
     * skill is authoritative; the owning lesson skill is the fallback for legacy quiz content that has
     * no question-level skill. Draft/in-progress attempts are excluded by the status predicate.
     */
    @Query("""
            select distinct coalesce(question.skillType, lesson.skillType)
            from QuestionAnswer answer
            join answer.quizAttempt attempt
            join answer.question question
            join question.lesson lesson
            where attempt.user = :user
              and attempt.status = :status
              and (answer.selectedOption is not null
                   or (answer.answerText is not null and trim(answer.answerText) <> ''))
            """)
    List<SkillType> findDistinctAnsweredSkillsByUserAndAttemptStatus(
            @Param("user") User user,
            @Param("status") QuizAttemptStatus status);

    /**
     * Bounded recent history read: answers belonging to the already-selected recent submitted
     * attempts, ordered newest first. Raw answer text is never serialized into recommendation evidence.
     */
    @Query("""
            select answer from QuestionAnswer answer
            join fetch answer.quizAttempt attempt
            join fetch answer.question question
            left join fetch question.lesson
            where attempt.id in :attemptIds
            order by attempt.submittedAt desc, answer.answerEventOrder desc
            """)
    List<QuestionAnswer> findRecentSubmittedByAttemptIdsWithQuestion(
            @Param("attemptIds") Collection<Long> attemptIds);
}
