package com.learne.backend.teacher.student.service;

import com.learne.backend.domain.auth.User;
import com.learne.backend.jobs.service.JobErrorCode;
import com.learne.backend.jobs.service.JobStore;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The single cancellation path for teacher lock, admin lock of a student, and email correction. */
@Service
public class StudentInvitationCancellationService {
    private final JobStore jobs;

    public StudentInvitationCancellationService(JobStore jobs) { this.jobs = jobs; }

    /** Joins the caller's transaction, which is expected to hold the student's write lock. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void cancelPending(User student) {
        if (student == null) throw new IllegalArgumentException("Invalid student invitation");
        UUID generation = student.getInvitationGeneration();
        // Without a generation no invitation mail was ever issued for this account.
        if (generation == null) return;
        jobs.cancelPendingInvitation(dedupeKey(student.getId(), generation), JobErrorCode.INVITATION_CANCELLED.name());
    }

    /** Deterministic dedupe key of the invitation mail job issued for one student generation. */
    public static String dedupeKey(Long studentId, UUID generation) {
        if (studentId == null || generation == null) throw new IllegalArgumentException("Invalid student invitation");
        return "student-invitation:" + studentId + ":" + generation;
    }
}
