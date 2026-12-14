package com.learne.backend.teacher.content.repository;

import com.learne.backend.teacher.content.entity.CourseVisibilityRequest;
import com.learne.backend.teacher.content.enums.CourseVisibilityRequestStatus;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseVisibilityRequestRepository extends JpaRepository<CourseVisibilityRequest, Long> {
    Optional<CourseVisibilityRequest> findTopByCourse_IdOrderByRequestedAtDescIdDesc(Long courseId);

    List<CourseVisibilityRequest> findByCourse_IdInOrderByRequestedAtDescIdDesc(Collection<Long> courseIds);

    @EntityGraph(attributePaths = {"course", "course.teacher", "teacher", "decidedBy"})
    List<CourseVisibilityRequest> findByStatusOrderByRequestedAtAscIdAsc(CourseVisibilityRequestStatus status);

    boolean existsByCourse_IdAndStatus(Long courseId, CourseVisibilityRequestStatus status);

    long countByStatus(CourseVisibilityRequestStatus status);

    @Query("select request.course.id from CourseVisibilityRequest request where request.id = :id")
    Optional<Long> findCourseIdById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select request from CourseVisibilityRequest request where request.id = :id")
    Optional<CourseVisibilityRequest> findLockedById(@Param("id") Long id);
}
