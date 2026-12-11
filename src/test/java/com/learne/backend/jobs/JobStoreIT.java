package com.learne.backend.jobs;

import static org.assertj.core.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import com.learne.backend.jobs.model.*;
import com.learne.backend.jobs.service.JobErrorCode;
import org.springframework.transaction.support.TransactionTemplate;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class JobStoreIT extends JobsPostgresTestSupport {
    @Test
    void producerStoresCorrectLanePriorityAndAttemptDefaultsForEveryType() {
        for (JobType type : JobType.values()) {
            QueueName queue = switch (type) {
                case COURSE_ENRICHMENT -> QueueName.AI;
                case REGISTRATION_OTP_MAIL, PASSWORD_RESET_MAIL, TEACHER_INVITATION_MAIL, STUDENT_INVITATION_MAIL -> QueueName.MAIL_AUTH;
                case PAYMENT_CONFIRMATION_MAIL, COURSE_PENDING_REVIEW_MAIL, COURSE_REVIEW_RESULT_MAIL -> QueueName.MAIL_NOTICE;
                case MEDIA_CLEANUP -> QueueName.MEDIA;
            };
            int priority = type == JobType.TEACHER_INVITATION_MAIL || type == JobType.STUDENT_INVITATION_MAIL ? 1 : 0;
            var job = new JobSpec(UUID.randomUUID(), queue, type, 1, priority, type.name(), "{}", null, null);
            UUID id = new TransactionTemplate(manager).execute(status -> store.enqueue(job));
            assertThat(jdbc.queryForMap("select queue,type,max_attempts,priority,payload_version,state,attempts from background_jobs where id=?", id))
                    .containsEntry("queue", queue.name()).containsEntry("type", type.name())
                    .containsEntry("max_attempts", queue == QueueName.AI ? 3 : 5)
                    .containsEntry("priority", priority).containsEntry("payload_version", 1)
                    .containsEntry("state", JobState.READY.name()).containsEntry("attempts", 0);
        }
    }

    @Test
    void studentInvitationIsMailAuthOnlyWithPriorityOne() {
        assertThat(com.learne.backend.jobs.service.JobRegistry.queueFor(JobType.STUDENT_INVITATION_MAIL)).isEqualTo(QueueName.MAIL_AUTH);
        UUID id = new TransactionTemplate(manager).execute(status -> store.enqueue(new JobSpec(UUID.randomUUID(), QueueName.MAIL_AUTH,
                JobType.STUDENT_INVITATION_MAIL, 1, 1, "student-invitation:7:generation", "{}", Instant.now().plusSeconds(86400),
                new Ciphertext("test-v1", new byte[12], new byte[16]))));
        assertThat(jdbc.queryForMap("select queue,type,priority,payload_version,expires_at,secret_key_id from background_jobs where id=?", id))
                .containsEntry("queue", "MAIL_AUTH").containsEntry("type", "STUDENT_INVITATION_MAIL")
                .containsEntry("priority", 1).containsEntry("payload_version", 1)
                .containsEntry("secret_key_id", "test-v1").extractingByKey("expires_at").isNotNull();
        // Any other lane or priority is rejected before reaching the queue.
        for (JobSpec invalid : List.of(
                new JobSpec(UUID.randomUUID(), QueueName.MAIL_NOTICE, JobType.STUDENT_INVITATION_MAIL, 1, 1, "bad", "{}", null, null),
                new JobSpec(UUID.randomUUID(), QueueName.MAIL_AUTH, JobType.STUDENT_INVITATION_MAIL, 1, 0, "bad", "{}", null, null),
                new JobSpec(UUID.randomUUID(), QueueName.MAIL_AUTH, JobType.STUDENT_INVITATION_MAIL, 1, 2, "bad", "{}", null, null),
                new JobSpec(UUID.randomUUID(), QueueName.AI, JobType.STUDENT_INVITATION_MAIL, 1, 1, "bad", "{}", null, null))) {
            assertThatThrownBy(() -> new TransactionTemplate(manager).execute(status -> store.enqueue(invalid)))
                    .isInstanceOf(IllegalArgumentException.class).hasMessage("Invalid job lane or priority").hasNoCause();
        }
        assertThat(jdbc.queryForObject("select count(*) from background_jobs", Integer.class)).isOne();
    }

    @Test
    void migrationCreatesNativeQueueSchema() {
        assertThat(jdbc.queryForObject("select to_regclass('public.background_jobs')::text", String.class))
                .isEqualTo("background_jobs");
        assertThat(jdbc.queryForObject("select data_type from information_schema.columns where table_name='background_jobs' and column_name='payload'", String.class))
                .isEqualTo("jsonb");
        assertThat(jdbc.queryForObject("select count(*) from information_schema.columns where table_name='background_jobs'", Integer.class))
                .isEqualTo(21);
        assertThat(jdbc.queryForObject("select count(*) from information_schema.table_constraints where table_name='background_jobs' and constraint_type='FOREIGN KEY'", Integer.class))
                .isZero();
    }

    @Test
    void createsOrderedPartialIndexes() {
        assertIndex("due", "(queue, priority, available_at, created_at, id)", "READY", "RETRY_WAIT");
        assertIndex("running", "(lease_until, id)", "RUNNING");
        assertIndex("expiry", "(expires_at, id)", "secret_ciphertext IS NOT NULL");
        assertIndex("terminal", "(completed_at, id)", "SUCCEEDED", "SKIPPED", "DEAD");
    }

    @Test
    void acceptsDefaultsAndEnforcesIdentityAndDedupe() {
        UUID id = insert();
        var row = jdbc.queryForMap("select * from background_jobs where id=?", id);
        assertThat(row).containsEntry("state", "READY").containsEntry("attempts", 0);
        assertThat(((Number) row.get("priority")).intValue()).isZero();
        assertThat(row.get("available_at")).isNotNull();
        assertThat(row.get("created_at")).isNotNull();
        assertThat(row.get("updated_at")).isNotNull();
        assertThatThrownBy(() -> jdbc.update("insert into background_jobs select * from background_jobs where id=?", id))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("insert into background_jobs(id,queue,type,payload_version,dedupe_key,payload,max_attempts) select ?,queue,type,payload_version,dedupe_key,payload,max_attempts from background_jobs where id=?", UUID.randomUUID(), id))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsInvalidPayloadCountersQueueAndState() {
        UUID id = insert();
        for (String assignment : new String[]{"queue='OTHER'", "state='OTHER'", "payload_version=0", "attempts=-1", "max_attempts=0", "payload='[]'::jsonb", "payload='null'::jsonb", "payload='1'::jsonb", "type=null", "dedupe_key=null"}) {
            assertThatThrownBy(() -> jdbc.update("update background_jobs set " + assignment + " where id=?", id))
                    .as(assignment).isInstanceOf(DataIntegrityViolationException.class);
        }
    }

    @Test
    void enforcesLeaseStatePairing() {
        UUID id = insert();
        for (String assignment : new String[]{"state='RUNNING'", "lease_token='00000000-0000-0000-0000-000000000001'", "lease_until=clock_timestamp()", "state='RUNNING',lease_token='00000000-0000-0000-0000-000000000001'", "state='RUNNING',lease_until=clock_timestamp()"}) {
            assertThatThrownBy(() -> jdbc.update("update background_jobs set " + assignment + " where id=?", id))
                    .as(assignment).isInstanceOf(DataIntegrityViolationException.class);
        }
        jdbc.update("update background_jobs set state='RUNNING',lease_token=?,lease_until=clock_timestamp() where id=?", UUID.randomUUID(), id);
        assertThatThrownBy(() -> jdbc.update("update background_jobs set state='READY' where id=?", id))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void enforcesCompleteSecretTripleAndTwelveByteNonce() {
        UUID id = insert();
        for (String assignment : new String[]{"secret_key_id='key'", "secret_nonce=decode('00','hex')", "secret_ciphertext=decode('01','hex')", "secret_key_id='key',secret_nonce=decode('00','hex'),secret_ciphertext=decode('01','hex')", "secret_key_id='key',secret_nonce=decode(repeat('00',12),'hex')"}) {
            assertThatThrownBy(() -> jdbc.update("update background_jobs set " + assignment + " where id=?", id))
                    .as(assignment).isInstanceOf(DataIntegrityViolationException.class);
        }
        jdbc.update("update background_jobs set secret_key_id='key',secret_nonce=decode(repeat('00',12),'hex'),secret_ciphertext=decode('01','hex') where id=?", id);
    }

    @Test
    void terminalStatesRequireCompletionAndActiveStatesForbidIt() {
        UUID id = insert();
        for (String state : new String[]{"SUCCEEDED", "SKIPPED", "DEAD"}) {
            assertThatThrownBy(() -> jdbc.update("update background_jobs set state=? where id=?", state, id))
                    .isInstanceOf(DataIntegrityViolationException.class);
            jdbc.update("update background_jobs set state=?,completed_at=clock_timestamp() where id=?", state, id);
            assertThatThrownBy(() -> jdbc.update("update background_jobs set completed_at=null where id=?", id))
                    .isInstanceOf(DataIntegrityViolationException.class);
            jdbc.update("update background_jobs set state='READY',completed_at=null where id=?", id);
        }
        for (String state : new String[]{"READY", "RETRY_WAIT"}) {
            assertThatThrownBy(() -> jdbc.update("update background_jobs set state=?,completed_at=clock_timestamp() where id=?", state, id))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }
    }

    @Test
    void cancelPendingInvitationSkipsReadyAndRetryWaitButNotRunning() {
        UUID generation = UUID.randomUUID();
        String current = "student-invitation:11:" + generation;
        String waiting = "student-invitation:12:" + generation;
        String leased = "student-invitation:13:" + generation;
        String newer = "student-invitation:11:" + UUID.randomUUID();
        String reset = "password-reset:11";
        // Claim while only one invitation is queued so the lease is known to belong to `leased`.
        UUID leasedId = invitation(leased);
        var lease = new TransactionTemplate(manager).execute(status -> store.claim(QueueName.MAIL_AUTH,
                Map.of(JobType.STUDENT_INVITATION_MAIL, Set.of(1)), Duration.ofMinutes(1))).orElseThrow();
        assertThat(lease.jobId()).isEqualTo(leasedId);
        UUID currentId = invitation(current);
        UUID waitingId = invitation(waiting);
        UUID newerId = invitation(newer);
        jdbc.update("update background_jobs set state='RETRY_WAIT',available_at=clock_timestamp()+interval '1 hour' where id=?", waitingId);
        UUID resetId = new TransactionTemplate(manager).execute(status -> store.enqueue(new JobSpec(UUID.randomUUID(), QueueName.MAIL_AUTH,
                JobType.PASSWORD_RESET_MAIL, 1, 0, reset, "{}", null, new Ciphertext("test-v1", new byte[12], new byte[16]))));
        var runningBefore = row(leasedId);

        String code = JobErrorCode.INVITATION_CANCELLED.name();
        assertThat(cancel(current, code)).isOne();
        assertThat(cancel(waiting, code)).isOne();
        for (UUID id : List.of(currentId, waitingId)) {
            assertThat(row(id)).containsEntry("state", "SKIPPED").containsEntry("last_error_code", code)
                    .containsEntry("lease_token", null).containsEntry("lease_until", null)
                    .containsEntry("secret_key_id", null).containsEntry("secret_nonce", null).containsEntry("secret_ciphertext", null)
                    .containsEntry("attempts", 0);
            assertThat(row(id).get("completed_at")).isNotNull();
            assertThat(row(id).get("expires_at")).isNotNull();
            assertThat(jdbc.queryForObject("select payload::text from background_jobs where id=?", String.class, id)).isEqualTo("{}");
        }
        // A later generation, another mail type, and a repeat call are all left alone.
        assertThat(cancel(current, code)).isZero();
        for (UUID id : List.of(newerId, resetId)) assertThat(row(id)).containsEntry("state", "READY").containsEntry("secret_key_id", "test-v1")
                .containsEntry("last_error_code", null).containsEntry("completed_at", null);
        // A leased job stays owned by its worker and can still finish normally.
        assertThat(cancel(leased, code)).isZero();
        var runningAfter = row(leasedId);
        for (String column : List.of("state", "attempts", "lease_token", "lease_until", "secret_key_id", "secret_nonce",
                "secret_ciphertext", "completed_at", "last_error_code", "updated_at")) {
            assertThat(runningAfter.get(column)).as(column).isEqualTo(runningBefore.get(column));
        }
        assertThat(runningAfter).containsEntry("state", "RUNNING").containsEntry("secret_key_id", "test-v1");
        boolean leaseCurrent = new TransactionTemplate(manager).execute(status -> store.isLeaseCurrent(lease));
        assertThat(leaseCurrent).isTrue();
        boolean finished = new TransactionTemplate(manager).execute(status -> store.complete(lease, JobState.SUCCEEDED, null));
        assertThat(finished).isTrue();
        assertThat(row(leasedId)).containsEntry("state", "SUCCEEDED").containsEntry("last_error_code", null);

        assertThatThrownBy(() -> cancel(current, "UNREVIEWED")).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid job safe code").hasNoCause();
        for (String invalid : new String[]{null, "", " "}) {
            assertThatThrownBy(() -> cancel(invalid, code)).isInstanceOf(IllegalArgumentException.class).hasNoCause();
        }
    }

    private int cancel(String dedupeKey, String code) {
        return new TransactionTemplate(manager).execute(status -> store.cancelPendingInvitation(dedupeKey, code));
    }

    private UUID invitation(String dedupeKey) {
        return new TransactionTemplate(manager).execute(status -> store.enqueue(new JobSpec(UUID.randomUUID(), QueueName.MAIL_AUTH,
                JobType.STUDENT_INVITATION_MAIL, 1, 1, dedupeKey, "{}", Instant.now().plusSeconds(3600),
                new Ciphertext("test-v1", new byte[12], new byte[16]))));
    }

    private Map<String, Object> row(UUID id) { return jdbc.queryForMap("select * from background_jobs where id=?", id); }

    private UUID insert() {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into background_jobs(id,queue,type,payload_version,dedupe_key,payload,max_attempts) values (?,'AI','TEST',1,?,'{}'::jsonb,3)", id, id.toString());
        return id;
    }

    private void assertIndex(String suffix, String columns, String... predicates) {
        String ddl = jdbc.queryForObject("select indexdef from pg_indexes where schemaname='public' and indexname=?", String.class, "idx_background_jobs_" + suffix);
        assertThat(ddl).contains(columns).contains("WHERE").contains(predicates);
    }
}
