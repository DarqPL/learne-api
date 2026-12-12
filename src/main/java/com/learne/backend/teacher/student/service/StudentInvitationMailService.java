package com.learne.backend.teacher.student.service;

import com.learne.backend.domain.auth.User;
import com.learne.backend.mail.model.MailPayload;
import com.learne.backend.mail.model.MailTemplate;
import com.learne.backend.mail.service.MailJobProducer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentInvitationMailService {
    private final MailJobProducer producer;

    public StudentInvitationMailService(MailJobProducer producer) {
        this.producer = producer;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void sendStudentInvitation(User student, String password, UUID generation, Instant deadline) {
        var payload = new MailPayload(student.getId(), student.getEmail(), student.getFullName(),
                MailTemplate.STUDENT_INVITATION, generation.toString(), deadline,
                null, null, null, null, null, Map.of());
        byte[] secret = password.getBytes(StandardCharsets.UTF_8);
        try {
            producer.enqueue(MailTemplate.STUDENT_INVITATION.jobType(),
                    StudentInvitationCancellationService.dedupeKey(student.getId(), generation), payload, secret);
        } finally {
            Arrays.fill(secret, (byte) 0);
        }
    }
}
