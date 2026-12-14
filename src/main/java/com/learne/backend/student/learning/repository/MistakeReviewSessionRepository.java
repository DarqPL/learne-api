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
     */
    @Query("""
            select count(sessionQuestion) from MistakeReviewSessionQuestion sessionQuestion
            join sessionQuestion.question question
            join question.lesson lesson
            join lesson.topic topic
            join topic.course course
            where sessionQuestion.session.id = :sessionId
              and course.status <> :approved
            """)
    long countQuestionsOutsideCourseStatus(
            @Param("sessionId") Long sessionId,
            @Param("approved") ContentStatus approved);
}
