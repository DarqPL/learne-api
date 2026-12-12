package com.learne.backend.domain.auth;

import com.learne.backend.admin.dashboard.repository.AdminDashboardOverviewRow;
import com.learne.backend.admin.user.dto.AdminStudentSummaryResponse;
import com.learne.backend.student.learning.enums.LessonProgressStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);

    Optional<User> findByEmailIgnoreCase(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select user from User user where user.email = :email")
    Optional<User> findByEmailForUpdate(@Param("email") String email);

    Optional<User> findByIdAndRole(Long id, UserRole role);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select user from User user where user.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);

    long countByRole(UserRole role);

    long countByRoleAndLocked(UserRole role, boolean locked);

    @Query("""
            select (select count(student) from User student where student.role = com.learne.backend.domain.auth.UserRole.STUDENT) as totalStudents,
                   (select count(student) from User student where student.role = com.learne.backend.domain.auth.UserRole.STUDENT and student.locked = true) as lockedStudents,
                   (select count(teacher) from User teacher where teacher.role = com.learne.backend.domain.auth.UserRole.TEACHER) as totalTeachers,
                   (select count(teacher) from User teacher where teacher.role = com.learne.backend.domain.auth.UserRole.TEACHER and teacher.locked = true) as lockedTeachers,
                   (select count(course) from Course course) as totalCourses,
                   (select count(enrollment) from CourseEnrollment enrollment) as totalEnrollments
            """)
    AdminDashboardOverviewRow adminDashboardOverview();

    List<User> findByRoleOrderByCreatedAtAsc(UserRole role);

    Page<User> findByRole(UserRole role, Pageable pageable);

    @Query("select user from User user where user.role = :role order by user.createdAt asc, user.id asc")
    List<User> findUsersByRole(@Param("role") UserRole role);

    @Query("""
            select new com.learne.backend.admin.user.dto.AdminStudentSummaryResponse(
                user.id,
                user.fullName,
                user.email,
                user.locked,
                user.mustChangePassword,
                coalesce(stats.totalXp, 0),
                coalesce(stats.currentStreakDays, 0),
                coalesce(stats.longestStreakDays, 0),
                stats.lastActivityDate,
                (select count(enrollment) from CourseEnrollment enrollment where enrollment.user = user),
                (select count(progress) from LessonProgress progress where progress.user = user and progress.status = :completedStatus)
            )
            from User user
            left join UserStats stats on stats.user = user
            where user.role = :role
            order by user.createdAt asc, user.id asc
            """)
    Page<AdminStudentSummaryResponse> findStudentSummaries(
            @Param("role") UserRole role,
            @Param("completedStatus") LessonProgressStatus completedStatus,
            Pageable pageable);
}
