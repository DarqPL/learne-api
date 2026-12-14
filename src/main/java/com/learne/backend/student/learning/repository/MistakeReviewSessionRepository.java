package com.learne.backend.student.learning.repository;

import com.learne.backend.domain.auth.User;
import com.learne.backend.student.learning.entity.MistakeReviewSession;
import com.learne.backend.teacher.content.enums.ContentStatus;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MistakeReviewSessionRepository extends JpaRepository<MistakeReviewSession, Long> {
    Optional<MistakeReviewSession> findByIdAndUser(Long id, User user);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select session from MistakeReviewSession session where session.id = :id and session.user = :user")
    Optional<MistakeReviewSession> findByIdAndUserForUpdate(@Param("id") Long id, @Param("user") User user);

    /**
     * Counts stored session questions whose live source question now resolves to a course outside the
     * given status. Session rows keep snapshots, so a course hidden after the session was created must
     * be detected through the live question graph before the snapshot is returned.
     *
     * <p>Joins are left joins on purpose: {@code question_id} is {@code ON DELETE SET NULL}, so a hard
     * deleted source question must count as outside rather than disappearing from the count.</p>
     */
    @Query("""
            select count(sessionQuestion) from MistakeReviewSessionQuestion sessionQuestion
            left join sessionQuestion.question question
            left join question.lesson lesson
            left join lesson.topic topic
            left join topic.course course
            where sessionQuestion.session.id = :sessionId
              and (course is null or course.status <> :approved)
            """)
    long countQuestionsOutsideCourseStatus(
            @Param("sessionId") Long sessionId,
            @Param("approved") ContentStatus approved);
}
