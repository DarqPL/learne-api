package com.learne.backend.teacher.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.teacher.content.entity.Course;
import com.learne.backend.teacher.content.entity.CourseVisibilityRequest;
import com.learne.backend.teacher.content.enums.CourseVisibilityRequestStatus;
import com.learne.backend.teacher.content.enums.CourseVisibilityRequestType;
import com.learne.backend.teacher.content.repository.CourseRepository;
import com.learne.backend.teacher.content.repository.CourseVisibilityRequestRepository;
import com.learne.backend.testsupport.SubmissionHttpPostgresSupport;
import com.learne.backend.testsupport.TestDatabaseCleaner;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@SpringBootTest
class CourseVisibilityRequestPersistenceTests extends SubmissionHttpPostgresSupport {
    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private CourseRepository courses;

    @Autowired
    private CourseVisibilityRequestRepository requests;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        TestDatabaseCleaner.clean(jdbc);
    }

    @Test
    void persistsPendingRequestAndCourseHiddenAuditFields() {
        User teacher = saveUser("visibility-owner@example.com", UserRole.TEACHER);
        jdbc.update("""
                insert into courses(teacher_id,name,type,level,status,published_at)
                values (?, 'Hidden Course', 'GRAMMAR', 'A2', 'APPROVED', current_timestamp)
                """, teacher.getId());
        long courseId = jdbc.queryForObject("select id from courses where name='Hidden Course'", Long.class);

        Course course = courses.findById(courseId).orElseThrow();
        course.setHiddenAt(Instant.parse("2026-12-14T00:00:00Z"));
        course.setHiddenBy(teacher);
        courses.saveAndFlush(course);

        CourseVisibilityRequest request = new CourseVisibilityRequest();
        request.setCourse(course);
        request.setTeacher(teacher);
        request.setRequestType(CourseVisibilityRequestType.HIDE);
        request.setStatus(CourseVisibilityRequestStatus.PENDING);
        request.setReason("  No longer offered  ");
        CourseVisibilityRequest saved = requests.saveAndFlush(request);

        assertThat(requests.findTopByCourse_IdOrderByRequestedAtDescIdDesc(courseId))
                .get().extracting(CourseVisibilityRequest::getId).isEqualTo(saved.getId());
        assertThat(courses.findById(courseId).orElseThrow().getHiddenAt()).isEqualTo(Instant.parse("2026-12-14T00:00:00Z"));
    }

    @Test
    void rejectsSecondPendingRequestForSameCourse() {
        User teacher = saveUser("visibility-duplicate@example.com", UserRole.TEACHER);
        jdbc.update("""
                insert into courses(teacher_id,name,type,level,status,published_at)
                values (?, 'Duplicate Course', 'GRAMMAR', 'A2', 'APPROVED', current_timestamp)
                """, teacher.getId());
        long courseId = jdbc.queryForObject("select id from courses where name='Duplicate Course'", Long.class);
        Course course = courses.findById(courseId).orElseThrow();

        requests.saveAndFlush(pendingRequest(course, teacher, CourseVisibilityRequestType.HIDE, "No longer offered"));

        CourseVisibilityRequest second = pendingRequest(
                course, teacher, CourseVisibilityRequestType.SHOW, "Offering it again");

        assertThatThrownBy(() -> requests.saveAndFlush(second))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void acceptsVisibilityNotificationTypes() {
        User teacher = saveUser("visibility-notify@example.com", UserRole.TEACHER);
        jdbc.update("""
                insert into user_notifications(id,user_id,type,dedupe_key,message)
                values (gen_random_uuid(),?,'COURSE_VISIBILITY_REQUEST_APPROVED','visibility:1','ok')
                """, teacher.getId());
        assertThat(jdbc.queryForObject(
                "select count(*) from user_notifications where user_id=? and type='COURSE_VISIBILITY_REQUEST_APPROVED'",
                Integer.class, teacher.getId())).isOne();
    }

    private CourseVisibilityRequest pendingRequest(
            Course course, User teacher, CourseVisibilityRequestType type, String reason) {
        CourseVisibilityRequest request = new CourseVisibilityRequest();
        request.setCourse(course);
        request.setTeacher(teacher);
        request.setRequestType(type);
        request.setStatus(CourseVisibilityRequestStatus.PENDING);
        request.setReason(reason);
        return request;
    }

    private User saveUser(String email, UserRole role) {
        User user = new User();
        user.setEmail(email);
        user.setFullName(role.name() + " User");
        user.setPasswordHash(passwordEncoder.encode("Password123"));
        user.setRole(role);
        user.setActive(true);
        user.setLocked(false);
        user.setMustChangePassword(false);
        return users.save(user);
    }
}
