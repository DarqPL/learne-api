package com.learne.backend.teacher.student;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.learne.backend.domain.auth.User;
import com.learne.backend.jobs.service.JobErrorCode;
import com.learne.backend.jobs.service.JobStore;
import com.learne.backend.teacher.student.service.StudentInvitationCancellationService;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StudentInvitationCancellationServiceTests {
    private static final long STUDENT_ID = 42L;
    private static final UUID GENERATION = UUID.randomUUID();

    @Test
    void cancelsTheCurrentGenerationByDedupeKeyWithTheReviewedCode() {
        JobStore jobs = mock(JobStore.class);

        new StudentInvitationCancellationService(jobs).cancelPending(student(STUDENT_ID, GENERATION));

        verify(jobs).cancelPendingInvitation("student-invitation:42:" + GENERATION, JobErrorCode.INVITATION_CANCELLED.name());
        verifyNoMoreInteractions(jobs);
    }

    @Test
    void isANoOpWhenNoInvitationGenerationExists() {
        JobStore jobs = mock(JobStore.class);

        new StudentInvitationCancellationService(jobs).cancelPending(student(STUDENT_ID, null));

        verifyNoInteractions(jobs);
    }

    @Test
    void rejectsAStudentThatHasAGenerationButNoIdentity() {
        JobStore jobs = mock(JobStore.class);

        assertThatThrownBy(() -> new StudentInvitationCancellationService(jobs).cancelPending(student(null, GENERATION)))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("Invalid student invitation").hasNoCause();
        verifyNoInteractions(jobs);
    }

    @Test
    void dedupeKeyMatchesTheProducerContract() {
        assertThat(StudentInvitationCancellationService.dedupeKey(STUDENT_ID, GENERATION))
                .isEqualTo("student-invitation:42:" + GENERATION).hasSizeLessThanOrEqualTo(255);
    }

    private static User student(Long id, UUID generation) {
        User student = mock(User.class);
        when(student.getId()).thenReturn(id);
        when(student.getInvitationGeneration()).thenReturn(generation);
        return student;
    }
}
