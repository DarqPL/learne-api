package com.learne.backend.teacher.student.service;

import com.learne.backend.jobs.service.JobErrorCode;
import com.learne.backend.teacher.student.dto.TeacherStudentInvitationResponse;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * PostgreSQL-specific invitation delivery reader for teacher-owned students. The H2 API tests mock
 * this bean, so list rendering stays testable without native JSON or LATERAL SQL.
 */
@Service
public class StudentInvitationDeliveryService {
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);

    private final JdbcTemplate jdbc;

    public StudentInvitationDeliveryService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Map<Long, TeacherStudentInvitationResponse> deliveryByStudentIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return Map.of();
        var result = new HashMap<Long, TeacherStudentInvitationResponse>();
        Instant now = Instant.now();
        new NamedParameterJdbcTemplate(jdbc).query("""
                SELECT u.id,u.invitation_generation,u.is_active,u.is_locked,u.must_change_password,
                       j.id AS job_id,j.state,j.created_at,j.completed_at,j.expires_at,j.last_error_code
                FROM users u LEFT JOIN LATERAL (
                    SELECT id,state,created_at,completed_at,expires_at,last_error_code FROM background_jobs
                    WHERE type='STUDENT_INVITATION_MAIL' AND payload->>'recipientUserId'=u.id::text
                    AND payload->>'generation'=u.invitation_generation::text
                    ORDER BY created_at DESC,id DESC LIMIT 1
                ) j ON true WHERE u.id IN (:ids) AND u.role='STUDENT'
                """, Map.of("ids", ids), (RowCallbackHandler) rs -> {
            String state = rs.getString("state");
            String status = rs.getObject("invitation_generation") == null ? "NOT_REQUESTED"
                    : rs.getObject("job_id") == null ? "HISTORY_UNAVAILABLE" : switch (state) {
                        case "READY" -> "QUEUED";
                        case "RUNNING" -> "SENDING";
                        case "RETRY_WAIT" -> "RETRYING";
                        case "SUCCEEDED" -> "SENT";
                        case "DEAD" -> "FAILED";
                        case "SKIPPED" -> "SKIPPED";
                        default -> throw new IllegalStateException("Invalid invitation state");
                    };
            boolean eligible = rs.getBoolean("is_active") && !rs.getBoolean("is_locked")
                    && rs.getBoolean("must_change_password");
            Instant completedAt = instant(rs.getObject("completed_at"));
            boolean canResend = eligible
                    && (!pending(state) || expired(instant(rs.getObject("expires_at")), now))
                    && !coolingDown(state, completedAt, now);
            result.put(rs.getLong("id"), new TeacherStudentInvitationResponse(status,
                    instant(rs.getObject("created_at")), completedAt,
                    publicCode(rs.getString("last_error_code")), canResend));
        });
        return Map.copyOf(result);
    }

    private static boolean pending(String state) {
        return Set.of("READY", "RUNNING", "RETRY_WAIT").contains(state == null ? "" : state);
    }

    private static boolean expired(Instant deadline, Instant now) {
        return deadline != null && !deadline.isAfter(now);
    }

    private static boolean coolingDown(String state, Instant completedAt, Instant now) {
        return "SUCCEEDED".equals(state) && completedAt != null
                && completedAt.isAfter(now.minus(RESEND_COOLDOWN));
    }

    private static Instant instant(Object value) {
        if (value == null) return null;
        if (value instanceof Timestamp timestamp) return timestamp.toInstant();
        if (value instanceof OffsetDateTime timestamp) return timestamp.toInstant();
        return (Instant) value;
    }

    private static String publicCode(String code) {
        if (code == null) return null;
        try {
            return JobErrorCode.valueOf(code).name();
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
