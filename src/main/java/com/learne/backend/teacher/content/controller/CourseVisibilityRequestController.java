package com.learne.backend.teacher.content.controller;

import com.learne.backend.domain.auth.User;
import com.learne.backend.teacher.content.dto.CourseVisibilityRequestRequest;
import com.learne.backend.teacher.content.dto.TeacherCourseVisibilityRequestResponse;
import com.learne.backend.teacher.content.service.CourseVisibilityRequestService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/teacher/content")
class CourseVisibilityRequestController {
    private final CourseVisibilityRequestService visibilityRequests;

    CourseVisibilityRequestController(CourseVisibilityRequestService visibilityRequests) {
        this.visibilityRequests = visibilityRequests;
    }

    @PostMapping("/courses/{courseId}/visibility-requests")
    TeacherCourseVisibilityRequestResponse request(
            @PathVariable Long courseId,
            @Valid @RequestBody CourseVisibilityRequestRequest request,
            Authentication authentication) {
        return visibilityRequests.request(
                currentUser(authentication), courseId, request.type(), request.reason());
    }

    @DeleteMapping("/courses/{courseId}/visibility-requests/{requestId}")
    TeacherCourseVisibilityRequestResponse cancel(
            @PathVariable Long courseId,
            @PathVariable Long requestId,
            Authentication authentication) {
        return visibilityRequests.cancel(currentUser(authentication), courseId, requestId);
    }

    private User currentUser(Authentication authentication) {
        return (User) authentication.getPrincipal();
    }
}
