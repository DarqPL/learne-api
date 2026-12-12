package com.learne.backend.teacher.student.repository;

import com.learne.backend.domain.auth.User;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TeacherStudentRepository extends JpaRepository<User, Long> {

    @Query("""
            select student from User student
            where student.role = com.learne.backend.domain.auth.UserRole.STUDENT
              and student.ownerTeacher.id = :teacherId
              and (:q is null
                   or lower(student.fullName) like concat('%', :q, '%') escape '!'
                   or lower(student.email) like concat('%', :q, '%') escape '!')
            order by student.createdAt desc, student.id desc
            """)
    Page<User> findOwnedStudents(
            @Param("teacherId") Long teacherId,
            @Param("q") String q,
            Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select student from User student
            where student.id = :studentId
              and student.role = com.learne.backend.domain.auth.UserRole.STUDENT
              and student.ownerTeacher.id = :teacherId
            """)
    Optional<User> findOwnedStudentForUpdate(
            @Param("studentId") Long studentId,
            @Param("teacherId") Long teacherId);
}
