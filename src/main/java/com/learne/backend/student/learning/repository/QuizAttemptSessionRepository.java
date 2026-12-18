package com.learne.backend.student.learning.repository;

import com.learne.backend.domain.auth.User;
import com.learne.backend.student.learning.entity.CourseEnrollment;
import com.learne.backend.student.learning.entity.QuizAttemptSession;
import com.learne.backend.teacher.content.entity.Lesson;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuizAttemptSessionRepository extends JpaRepository<QuizAttemptSession, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select session from QuizAttemptSession session where session.id = :sessionId and session.user = :user")
    Optional<QuizAttemptSession> findByIdAndUserForUpdate(
            @Param("sessionId") Long sessionId,
            @Param("user") User user);

    @Query("""
            select session from QuizAttemptSession session
            where session.user = :user
              and session.courseEnrollment = :enrollment
              and session.lesson = :lesson
              and session.submittedAttempt is null
            order by session.startedAt asc, session.id asc
            """)
    List<QuizAttemptSession> findUnsubmittedOrdered(
            @Param("user") User user,
            @Param("enrollment") CourseEnrollment enrollment,
            @Param("lesson") Lesson lesson);
}
