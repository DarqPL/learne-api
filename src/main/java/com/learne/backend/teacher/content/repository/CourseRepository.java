package com.learne.backend.teacher.content.repository;

import com.learne.backend.domain.auth.User;
import com.learne.backend.student.learning.repository.CourseCatalogRow;
import com.learne.backend.student.learning.repository.CourseRecommendationCoverageRow;
import com.learne.backend.teacher.content.enums.ContentStatus;
import com.learne.backend.teacher.content.entity.Course;
import com.learne.backend.teacher.dashboard.repository.TeacherDashboardOverviewRow;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.time.Instant;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseRepository extends JpaRepository<Course, Long> {
    interface CourseStatusCountRow {
        ContentStatus getStatus();
        long getTotal();
    }

    List<Course> findByTeacherOrderByOrderIndexAscIdAsc(User teacher);

    @Query("""
            select course from Course course
            where course.teacher = :teacher
              and (:status is null or course.status = :status)
              and (:query is null or lower(course.name) like lower(concat('%', :query, '%')))
              and (course.orderIndex > :cursorOrderIndex
                   or (course.orderIndex = :cursorOrderIndex and course.id > :cursorId))
            order by course.orderIndex asc, course.id asc
            """)
    List<Course> findTeacherCoursePage(
            @Param("teacher") User teacher,
            @Param("status") ContentStatus status,
            @Param("query") String query,
            @Param("cursorOrderIndex") Integer cursorOrderIndex,
            @Param("cursorId") Long cursorId,
            Pageable pageable);

    long countByTeacher(User teacher);

    long countByTeacherAndStatus(User teacher, ContentStatus status);

    long countByStatus(ContentStatus status);

    @Query("""
            select course.status as status,
                   count(course) as total
            from Course course
            group by course.status
            """)
    List<CourseStatusCountRow> countByStatusGrouped();

    @Query("""
            select course.status as status,
                   count(course) as total
            from Course course
            where course.teacher = :teacher
            group by course.status
            """)
    List<CourseStatusCountRow> countByTeacherAndStatusGrouped(@Param("teacher") User teacher);

    @Query("""
            select count(distinct course.id) as totalCourses,
                   count(distinct enrollment.user.id) as totalStudents,
                   count(distinct lesson.id) as totalLessons,
                   count(distinct question.id) as totalQuestions
            from Course course
            left join course.topics topic
            left join topic.lessons lesson
            left join lesson.questions question
            left join CourseEnrollment enrollment on enrollment.course = course
            where course.teacher = :teacher
            """)
    TeacherDashboardOverviewRow teacherDashboardOverview(@Param("teacher") User teacher);

    List<Course> findTop5ByTeacherOrderByUpdatedAtDescIdDesc(User teacher);

    List<Course> findByStatusOrderByUpdatedAtAscIdAsc(ContentStatus status);

    Optional<Course> findByIdAndTeacher(Long id, User teacher);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Course> findLockedByIdAndTeacher(Long id, User teacher);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Course c where c.id = :id")
    Optional<Course> findLockedById(@Param("id") Long id);

    @Query("""
            select distinct c from Course c
            left join fetch c.topics t
            left join fetch t.lessons l
            left join fetch l.questions q
            left join fetch q.options
            where c.id = :id and c.teacher = :teacher
            """)
    Optional<Course> findDetailByIdAndTeacher(@Param("id") Long id, @Param("teacher") User teacher);

    @Query("""
            select c from Course c
            left join fetch c.teacher
            left join fetch c.reviewedBy
            where c.id = :id
            """)
    Optional<Course> findReviewDetailById(@Param("id") Long id);

    @Query("""
            select distinct c from Course c
            left join fetch c.teacher
            left join c.topics t
            left join t.lessons l
            left join l.questions q
            where c.status = :status
              and c.publishedAt is not null
              and (:level is null or c.level = :level)
              and (:teacherId is null or c.teacher.id = :teacherId)
              and exists (
                  select 1 from Lesson visibleLesson
                  join visibleLesson.topic visibleTopic
                  where visibleTopic.course = c
                    and visibleLesson.status = :status
                    and visibleLesson.placementTest = false
              )
            order by c.publishedAt desc, c.id desc
            """)
    List<Course> findStudentCatalog(@Param("status") ContentStatus status,
                                     @Param("level") String level,
                                     @Param("teacherId") Long teacherId);

    @Query("""
            select course.id as id,
                   course.name as name,
                   course.description as description,
                   course.type as type,
                   course.level as level,
                   teacher.id as teacherId,
                   teacher.fullName as teacherFullName,
                   teacher.email as teacherEmail,
                   teacher.avatarUrl as teacherAvatarUrl,
                   course.imageUrl as imageUrl,
                   count(distinct case when lesson.status = com.learne.backend.teacher.content.enums.ContentStatus.APPROVED then topic.id end) as approvedTopicCount,
                   count(distinct case when lesson.status = com.learne.backend.teacher.content.enums.ContentStatus.APPROVED then lesson.id end) as approvedLessonCount,
                   count(distinct case when lesson.status = com.learne.backend.teacher.content.enums.ContentStatus.APPROVED
                       and question.status = com.learne.backend.teacher.content.enums.ContentStatus.APPROVED then question.id end) as approvedQuestionCount,
                   course.publishedAt as publishedAt,
                   course.pricingType as pricingType,
                   course.priceAmountVnd as priceAmountVnd
            from Course course
            join course.teacher teacher
            left join course.topics topic
            left join topic.lessons lesson
            left join lesson.questions question
            where course.status = :status
              and course.publishedAt is not null
              and (:level is null or course.level = :level)
              and (:teacherId is null or teacher.id = :teacherId)
              and (:query is null
                   or lower(course.name) like lower(concat('%', :query, '%'))
                   or lower(coalesce(course.description, '')) like lower(concat('%', :query, '%'))
                   or lower(teacher.fullName) like lower(concat('%', :query, '%'))
                   or lower(teacher.email) like lower(concat('%', :query, '%')))
              and exists (
                  select 1 from Lesson visibleLesson
                  join visibleLesson.topic visibleTopic
                  where visibleTopic.course = course
                    and visibleLesson.status = :status
                    and visibleLesson.placementTest = false
              )
              and (course.publishedAt < :cursorPublishedAt
                   or (course.publishedAt = :cursorPublishedAt and course.id < :cursorId))
            group by course.id, course.name, course.description, course.type, course.level,
                     teacher.id, teacher.fullName, teacher.email, teacher.avatarUrl, course.imageUrl,
                     course.publishedAt, course.pricingType, course.priceAmountVnd
            order by course.publishedAt desc, course.id desc
            """)
    List<CourseCatalogRow> findStudentCatalogRows(@Param("status") ContentStatus status,
                                                  @Param("level") String level,
                                                  @Param("teacherId") Long teacherId,
                                                  @Param("query") String query,
                                                  @Param("cursorPublishedAt") Instant cursorPublishedAt,
                                                  @Param("cursorId") Long cursorId,
                                                  Pageable pageable);

    @Query("""
            select distinct c from Course c
            left join fetch c.teacher
            where c.id = :id and c.status = :status
              and c.publishedAt is not null
              and exists (
                  select 1 from Lesson visibleLesson
                  join visibleLesson.topic visibleTopic
                  where visibleTopic.course = c
                    and visibleLesson.status = :status
                    and visibleLesson.placementTest = false
              )
            """)
    Optional<Course> findStudentDetailByIdAndStatus(@Param("id") Long id, @Param("status") ContentStatus status);

    @Query("""
            select distinct c from Course c
            left join fetch c.teacher
            left join c.topics t
            left join t.lessons l
            where c.status = :status
            order by c.publishedAt desc, c.id desc
            """)
    List<Course> findApprovedCourseRecommendationCandidates(@Param("status") ContentStatus status);

    @Query("""
            select course.id as courseId,
                   course.name as courseName,
                   course.description as courseDescription,
                   course.type as courseType,
                   course.level as courseLevel,
                   teacher.fullName as teacherName,
                   topic.name as topicName,
                   lesson.skillType as lessonSkill,
                   question.skillType as questionSkill,
                   question.cefrLevel as questionCefrLevel,
                   question.knowledgePoint as knowledgePoint,
                   question.status as questionStatus
            from Course course
            join course.teacher teacher
            join course.topics topic
            join topic.lessons lesson
            left join lesson.questions question
            where course.status = :status
              and lesson.status = :status
              and lesson.placementTest = false
            order by course.id asc, topic.orderIndex asc, topic.id asc,
                     lesson.orderIndex asc, lesson.id asc,
                     question.orderIndex asc, question.id asc
            """)
    List<CourseRecommendationCoverageRow> findApprovedRecommendationCoverage(
            @Param("status") ContentStatus status);
}
