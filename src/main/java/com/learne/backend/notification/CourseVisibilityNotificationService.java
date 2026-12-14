package com.learne.backend.notification;

import com.learne.backend.teacher.content.entity.CourseVisibilityRequest;
import com.learne.backend.teacher.content.enums.CourseVisibilityRequestStatus;
import com.learne.backend.teacher.content.enums.CourseVisibilityRequestType;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CourseVisibilityNotificationService {
    private final NotificationRepository notifications;

    public CourseVisibilityNotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void decision(CourseVisibilityRequest request, CourseVisibilityRequestStatus decision) {
        if (decision != CourseVisibilityRequestStatus.APPROVED
                && decision != CourseVisibilityRequestStatus.REJECTED) {
            throw new IllegalArgumentException("Unsupported course visibility notification decision.");
        }
        String type = "COURSE_VISIBILITY_REQUEST_" + decision.name();
        String action = request.getRequestType() == CourseVisibilityRequestType.HIDE ? "hide" : "show";
        String outcome = decision.name().toLowerCase();
        String message = "Your request to " + action + " \"" + request.getCourse().getName()
                + "\" was " + outcome + ".";
        if (decision == CourseVisibilityRequestStatus.REJECTED
                && request.getDecisionReason() != null
                && !request.getDecisionReason().isBlank()) {
            message += " Reason: " + request.getDecisionReason().trim();
        }
        notifications.insertIfAbsent(new NotificationRepository.Intent(
                UUID.randomUUID(),
                request.getTeacher().getId(),
                type,
                null,
                request.getCourse().getId(),
                null,
                "course-visibility-request:" + request.getId() + ":" + decision.name(),
                message));
    }
}
