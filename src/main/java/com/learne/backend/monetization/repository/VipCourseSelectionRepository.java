package com.learne.backend.monetization.repository;

import com.learne.backend.domain.auth.User;
import com.learne.backend.monetization.entity.Subscription;
import com.learne.backend.monetization.entity.VipCourseSelection;
import com.learne.backend.teacher.content.entity.Course;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VipCourseSelectionRepository extends JpaRepository<VipCourseSelection, Long> {
    @Query("""
            select count(selection) > 0
            from VipCourseSelection selection
            where selection.user = :user
              and selection.course = :course
              and selection.subscription = :subscription
              and selection.replacedAt is null
            """)
    boolean existsActiveSelection(@Param("user") User user,
                                  @Param("course") Course course,
                                  @Param("subscription") Subscription subscription);

    long countBySubscriptionAndLevelAndReplacedAtIsNull(Subscription subscription, String level);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<VipCourseSelection> findByIdAndUserAndSubscriptionAndReplacedAtIsNull(
            Long id, User user, Subscription subscription);

    List<VipCourseSelection> findBySubscriptionAndReplacedAtIsNullOrderBySelectedAtAsc(Subscription subscription);

    Optional<VipCourseSelection> findBySubscriptionAndCourse(Subscription subscription, Course course);

    @Query("""
            select selection.course.id from VipCourseSelection selection
            where selection.subscription in :subscriptions
              and selection.course.id in :courseIds
              and selection.replacedAt is null
            """)
    List<Long> findActiveSelectedCourseIds(@Param("subscriptions") Collection<Subscription> subscriptions,
                                           @Param("courseIds") Collection<Long> courseIds);
}
