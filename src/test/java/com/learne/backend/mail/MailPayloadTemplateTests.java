package com.learne.backend.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.learne.backend.jobs.model.JobType;
import com.learne.backend.mail.model.MailPayload;
import com.learne.backend.mail.model.MailTemplate;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class MailPayloadTemplateTests {
    @Test void recipientNameMatchesExistingDatabaseBoundAndRejectsHeaderControls() {
        var codec = new com.learne.backend.mail.service.MailPayloadCodec(JsonMapper.builder().build());
        for (String name : java.util.List.of("N".repeat(201), "N".repeat(255), "N".repeat(256), "Name\r\nInjected")) {
            var p = new MailPayload(0, "student@example.test", name, MailTemplate.REGISTRATION_OTP,
                    java.util.UUID.randomUUID().toString(), Instant.now().plusSeconds(300), null, null, null, null, null, Map.of());
            if (name.length() <= 255 && !name.contains("\r"))
                assertThat(codec.canonicalize(p.template().jobType(), p).recipientName()).isEqualTo(name);
            else assertThatThrownBy(() -> codec.canonicalize(p.template().jobType(), p)).isInstanceOf(IllegalArgumentException.class);
        }
    }
    @Test
    void templatesMapToExactJobTypes() {
        assertThat(MailTemplate.values()).hasSize(7);
        for (MailTemplate value : MailTemplate.values()) {
            assertThat(value.jobType().name()).isEqualTo(value.name() + "_MAIL");
        }
    }

    private static MailPayload studentInvitation(String generation, Instant expiresAt, long recipientUserId, Map<String, String> values) {
        return new MailPayload(recipientUserId, "student@example.test", "Student", MailTemplate.STUDENT_INVITATION,
                generation, expiresAt, null, null, null, null, null, values);
    }

    @Test
    void studentInvitationRequiresSecretAndEmptyValues() {
        var codec = new com.learne.backend.mail.service.MailPayloadCodec(JsonMapper.builder().build());
        assertThat(com.learne.backend.mail.service.MailPayloadCodec.requiresSecret(MailTemplate.STUDENT_INVITATION)).isTrue();
        var payload = studentInvitation(UUID.randomUUID().toString(), Instant.parse("2030-01-01T00:00:00Z"), 7, Map.of());
        String json = codec.encode(payload);
        // Job metadata never carries the temporary password: only recipient, template, generation and expiry.
        assertThat(json).doesNotContainIgnoringCase("password").doesNotContain("secret");
        assertThat(codec.canonicalize(JobType.STUDENT_INVITATION_MAIL, payload)).isEqualTo(payload);
        assertThat(codec.decode(JobType.STUDENT_INVITATION_MAIL, json)).isEqualTo(payload);
        // Queued metadata must already be canonical; only the producer trims and lower-cases.
        assertThatThrownBy(() -> codec.decode(JobType.STUDENT_INVITATION_MAIL,
                json.replace("student@example.test", " STUDENT@Example.Test ")))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("Invalid mail payload");
        for (MailPayload invalid : List.of(
                studentInvitation(UUID.randomUUID().toString(), Instant.parse("2030-01-01T00:00:00Z"), 7, Map.of("password", "private-marker")),
                studentInvitation(UUID.randomUUID().toString(), Instant.parse("2030-01-01T00:00:00Z"), 0, Map.of()),
                studentInvitation(UUID.randomUUID().toString(), null, 7, Map.of()),
                studentInvitation(null, Instant.parse("2030-01-01T00:00:00Z"), 7, Map.of()))) {
            assertThatThrownBy(() -> codec.canonicalize(JobType.STUDENT_INVITATION_MAIL, invalid))
                    .isInstanceOf(IllegalArgumentException.class).hasMessage("Invalid mail payload").hasNoCause();
            assertThatThrownBy(() -> codec.decode(JobType.STUDENT_INVITATION_MAIL, codec.encode(invalid)))
                    .isInstanceOf(IllegalArgumentException.class).hasMessage("Invalid mail payload").hasNoCause();
        }
        // The same metadata is not valid under the teacher invitation job type, or with an extra value.
        assertThatThrownBy(() -> codec.canonicalize(JobType.TEACHER_INVITATION_MAIL, payload))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("Invalid mail payload");
        assertThatThrownBy(() -> codec.decode(JobType.STUDENT_INVITATION_MAIL,
                json.replace("\"values\":{}", "\"values\":{\"password\":\"private-marker\"}")))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("Invalid mail payload");
    }

    @Test
    void studentInvitationRejectsNonUuidGeneration() {
        var codec = new com.learne.backend.mail.service.MailPayloadCodec(JsonMapper.builder().build());
        String canonical = UUID.randomUUID().toString();
        assertThat(codec.canonicalize(JobType.STUDENT_INVITATION_MAIL,
                studentInvitation(canonical, Instant.parse("2030-01-01T00:00:00Z"), 7, Map.of())).generation()).isEqualTo(canonical);
        for (String generation : List.of("", "42", "teacher-generation", canonical.toUpperCase(Locale.ROOT),
                "{" + canonical + "}", "urn:uuid:" + canonical, canonical + " ", " " + canonical, canonical.replaceFirst("-", ""))) {
            assertThatThrownBy(() -> codec.canonicalize(JobType.STUDENT_INVITATION_MAIL,
                    studentInvitation(generation, Instant.parse("2030-01-01T00:00:00Z"), 7, Map.of())))
                    .as("generation=[" + generation + "]").isInstanceOf(IllegalArgumentException.class).hasMessage("Invalid mail payload").hasNoCause();
        }
    }

    @Test
    void payloadCopiesValuesUsesCamelCaseJsonAndRedactsDiagnostics() throws Exception {
        var values = new HashMap<String, String>();
        values.put("courseName", "Private course");
        var payload = new MailPayload(0L, "private@example.test", "Private recipient", MailTemplate.REGISTRATION_OTP,
                        "private-generation", Instant.parse("2026-10-18T00:00:00Z"), null, null, null, null, null, values);
        values.put("courseName", "Changed");
        Map<String, String> copied = payload.values();
        assertThat(copied).containsEntry("courseName", "Private course");
        assertThatThrownBy(() -> copied.put("other", "value")).isInstanceOf(UnsupportedOperationException.class);
        var mapper = JsonMapper.builder().build();
        var json = mapper.readTree(mapper.writeValueAsString(payload));
        assertThat(json.properties()).extracting(Map.Entry::getKey).containsExactlyInAnyOrder(
                "recipientUserId", "recipientEmail", "recipientName", "template", "generation", "expiresAt",
                "courseId", "revisionId", "submissionId", "decisionId", "orderId", "values");
        assertThat(json.get("recipientUserId").asLong()).isZero();
        assertThat(json.get("generation").asString()).isEqualTo("private-generation");
        assertThat(mapper.readValue(mapper.writeValueAsString(payload), MailPayload.class)).isEqualTo(payload);
        assertThat(payload.toString()).doesNotContain("private@example.test", "Private recipient", "Private course", "private-generation");
    }
}
