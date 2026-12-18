package com.learne.backend.student.learning.repository;

import com.learne.backend.domain.auth.User;
import com.learne.backend.student.learning.entity.CourseEnrollment;
import com.learne.backend.student.learning.enums.EnrollmentStatus;
import com.learne.backend.teacher.content.entity.Course;
import com.learne.backend.teacher.content.enums.ContentStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.time.Instant;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseEnrollmentRepository extends JpaRepository<CourseEnrollment, Long> {
    Optional<CourseEnrollment> findByUserAndCourse(User user, Course course);
    Optional<CourseEnrollment> findByIdAndUser(Long id, User user);
    List<CourseEnrollment> findByUserOrderByEnrolledAtDescIdDesc(User user);

    @Query("""
            select enrollment.id from CourseEnrollment enrollment
            where enrollment.user = :user
              and enrollment.course.status = :approved
              and (enrollment.enrolledAt < :cursorEnrolledAt
                   or (enrollment.enrolledAt = :cursorEnrolledAt and enrollment.id < :cursorId))
            order by enrollment.enrolledAt desc, enrollment.id desc
            """)
    List<Long> findPageIdsByUser(
            @Param("user") User user,
            @Param("approved") ContentStatus approved,
            @Param("cursorEnrolledAt") Instant cursorEnrolledAt,
            @Param("cursorId") Long cursorId,
            Pageable pageable);
    boolean existsByUserAndCourse(User user, Course course);
    boolean existsByUserAndStatus(User user, EnrollmentStatus status);
    long countByUser(User user);
    long countByUserAndStatusIn(User user, Collection<EnrollmentStatus> statuses);

    @Query("""
            select count(enrollment) from CourseEnrollment enrollment
            where enrollment.user = :user
              and enrollment.course.status = :approved
            """)
    long countByUserAndCourseStatus(@Param("user") User user, @Param("approved") ContentStatus approved);

    @Query("""
            select count(enrollment) from CourseEnrollment enrollment
            where enrollment.user = :user
              and enrollment.status in :statuses
              and enrollment.course.status = :approved
            """)
    long countByUserAndStatusInAndCourseStatus(
            @Param("user") User user,
            @Param("statuses") Collection<EnrollmentStatus> statuses,
            @Param("approved") ContentStatus approved);

    @Query("""
            select enrollment.course.id from CourseEnrollment enrollment
            where enrollment.user = :user and enrollment.course.id in :courseIds
            """)
    List<Long> findEnrolledCourseIds(@Param("user") User user, @Param("courseIds") Collection<Long> courseIds);

    @Query("""
            select enrollment from CourseEnrollment enrollment
            join fetch enrollment.course
            where enrollment.id = :id and enrollment.user = :user
            """)
    Optional<CourseEnrollment> findByIdAndUserWithCourse(@Param("id") Long id, @Param("user") User user);

    @Query("""
            select enrollment from CourseEnrollment enrollment
            join fetch enrollment.course
            where enrollment.id = :id and enrollment.user = :user and enrollment.status in :statuses
            """)
    Optional<CourseEnrollment> findByIdAndUserAndStatusInWithCourse(
            @Param("id") Long id,
            @Param("user") User user,
            @Param("statuses") Collection<EnrollmentStatus> statuses);

    boolean existsByUserAndCourseAndStatusIn(User user, Course course, Collection<EnrollmentStatus> statuses);

    @Query("""
            select distinct enrollment from CourseEnrollment enrollment
            join fetch enrollment.course course
            join fetch course.teacher
            left join fetch enrollment.lessonProgress progress
            left join fetch progress.lesson lesson
            left join fetch lesson.topic
            where enrollment.user = :user
            order by enrollment.enrolledAt desc, enrollment.id desc
            """)
    List<CourseEnrollment> findByUserWithDetailsOrderByEnrolledAtDescIdDesc(@Param("user") User user);

    @Query("""
            select distinct enrollment from CourseEnrollment enrollment
            join fetch enrollment.course course
            join fetch course.teacher
            left join fetch enrollment.lessonProgress progress
            left join fetch progress.lesson lesson
            left join fetch lesson.topic
            where enrollment.user = :user and enrollment.id in :ids
            """)
    List<CourseEnrollment> findByUserWithDetailsByIds(@Param("user") User user, @Param("ids") Collection<Long> ids);

    @Query("""
            select enrollment from CourseEnrollment enrollment
            join fetch enrollment.course course
            join fetch course.teacher
            where enrollment.user = :user and course.status = :approved
            order by enrollment.enrolledAt desc, enrollment.id desc
            """)
    List<CourseEnrollment> findRecentDashboardCoursesByUser(
            @Param("user") User user,
            @Param("approved") ContentStatus approved,
            Pageable pageable);

    @Query("""
            select count(distinct enrollment.user) from CourseEnrollment enrollment
            join enrollment.course course
            where course.teacher = :teacher
            """)
    long countDistinctStudentsByTeacher(@Param("teacher") User teacher);
}
