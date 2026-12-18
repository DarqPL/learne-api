package com.learne.backend.teacher.analytics.repository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class TeacherLessonAnalyticsRepository {
    private final JdbcTemplate jdbcTemplate;

    public TeacherLessonAnalyticsRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<StudentPageRow> findStudentPage(AttemptFilter filter, int limit, int offset) {
        List<Object> args = new ArrayList<>();
        String where = buildWhere(filter, args);
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.query("""
                select a.user_id as student_id, u.full_name, u.email
                from quiz_attempts a
                join users u on u.id = a.user_id
                where %s
                group by a.user_id, u.full_name, u.email
                order by max(a.submitted_at) desc, a.user_id asc
                limit ? offset ?
                """.formatted(where), (rs, rowNumber) -> new StudentPageRow(
                rs.getLong("student_id"),
                rs.getString("full_name"),
                rs.getString("email")), args.toArray());
    }

    public List<AttemptRow> findAttemptsForStudents(AttemptFilter filter, List<Long> studentIds) {
        if (studentIds.isEmpty()) {
            return List.of();
        }
        List<Object> args = new ArrayList<>();
        String where = buildWhere(filter, args);
        String placeholders = String.join(", ", Collections.nCopies(studentIds.size(), "?"));
        args.addAll(studentIds);
        return jdbcTemplate.query("""
                select a.id as attempt_id,
                       a.user_id as student_id,
                       (select count(*)
                        from quiz_attempts earlier
                        where earlier.user_id = a.user_id
                          and earlier.lesson_id = a.lesson_id
                          and (earlier.submitted_at < a.submitted_at
                               or (earlier.submitted_at = a.submitted_at and earlier.id < a.id))) + 1 as attempt_number,
                       a.submitted_at,
                       a.duration_seconds,
                       a.score_percent,
                       a.passed,
                       a.earned_xp
                from quiz_attempts a
                join users u on u.id = a.user_id
                where %s
                  and a.user_id in (%s)
                order by a.user_id asc, a.submitted_at desc, a.id desc
                """.formatted(where, placeholders), (rs, rowNumber) -> {
            LocalDateTime submittedAt = rs.getObject("submitted_at", LocalDateTime.class);
            return new AttemptRow(
                    rs.getLong("attempt_id"),
                    rs.getLong("student_id"),
                    rs.getInt("attempt_number"),
                    submittedAt == null ? null : submittedAt.toInstant(ZoneOffset.UTC),
                    rs.getObject("duration_seconds", Integer.class),
                    rs.getInt("score_percent"),
                    rs.getBoolean("passed"),
                    rs.getInt("earned_xp"));
        }, args.toArray());
    }

    public int findAttemptNumber(long attemptId) {
        List<Integer> attemptNumbers = jdbcTemplate.query("""
                select (select count(*)
                        from quiz_attempts earlier
                        where earlier.user_id = a.user_id
                          and earlier.lesson_id = a.lesson_id
                          and (earlier.submitted_at < a.submitted_at
                               or (earlier.submitted_at = a.submitted_at and earlier.id < a.id))) + 1
                from quiz_attempts a
                where a.id = ?
                """, (rs, rowNumber) -> rs.getInt(1), attemptId);
        return attemptNumbers.isEmpty() ? 0 : attemptNumbers.getFirst();
    }

    public Counts count(AttemptFilter filter) {
        List<Object> args = new ArrayList<>();
        String where = buildWhere(filter, args);
        Counts counts = jdbcTemplate.queryForObject("""
                select count(distinct a.user_id) as student_count, count(*) as attempt_count
                from quiz_attempts a
                join users u on u.id = a.user_id
                where %s
                """.formatted(where), (rs, rowNumber) -> new Counts(
                rs.getLong("student_count"),
                rs.getLong("attempt_count")), args.toArray());
        return counts == null ? new Counts(0L, 0L) : counts;
    }

    private static String buildWhere(AttemptFilter filter, List<Object> args) {
        StringBuilder where = new StringBuilder("a.lesson_id = ?");
        args.add(filter.lessonId());
        if (filter.escapedQuery() != null) {
            String pattern = "%" + filter.escapedQuery() + "%";
            where.append(" and (lower(u.full_name) like ? escape '!' or lower(u.email) like ? escape '!')");
            args.add(pattern);
            args.add(pattern);
        }
        if (filter.fromInclusive() != null) {
            where.append(" and a.submitted_at >= ?");
            args.add(LocalDateTime.ofInstant(filter.fromInclusive(), ZoneOffset.UTC));
        }
        if (filter.toExclusive() != null) {
            where.append(" and a.submitted_at < ?");
            args.add(LocalDateTime.ofInstant(filter.toExclusive(), ZoneOffset.UTC));
        }
        if (filter.passed() != null) {
            where.append(" and a.passed = ?");
            args.add(filter.passed());
        }
        return where.toString();
    }

    public record AttemptFilter(long lessonId, String escapedQuery, Instant fromInclusive, Instant toExclusive,
                                Boolean passed) {
    }

    public record StudentPageRow(long studentId, String fullName, String email) {
    }

    public record AttemptRow(long attemptId, long studentId, int attemptNumber, Instant submittedAt,
                             Integer durationSeconds, int scorePercent, boolean passed, int earnedXp) {
    }

    public record Counts(long studentCount, long attemptCount) {
    }
}
