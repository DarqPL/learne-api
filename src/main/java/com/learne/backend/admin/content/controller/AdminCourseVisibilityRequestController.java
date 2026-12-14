package com.learne.backend.admin.content.controller;

import com.learne.backend.admin.content.dto.AdminCourseVisibilityRequestResponse;
import com.learne.backend.admin.content.dto.RejectContentRequest;
import com.learne.backend.admin.content.service.AdminCourseVisibilityRequestService;
import com.learne.backend.domain.auth.User;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/content/course-visibility-requests")
class AdminCourseVisibilityRequestController {
    private final AdminCourseVisibilityRequestService visibilityRequests;

    AdminCourseVisibilityRequestController(AdminCourseVisibilityRequestService visibilityRequests) {
        this.visibilityRequests = visibilityRequests;
    }

    @GetMapping("/pending")
    List<AdminCourseVisibilityRequestResponse> listPending() {
        return visibilityRequests.listPending();
    }

    @PostMapping("/{requestId}/approve")
    AdminCourseVisibilityRequestResponse approve(
            @PathVariable Long requestId, Authentication authentication) {
        return visibilityRequests.approve(currentUser(authentication), requestId);
    }

    @PostMapping("/{requestId}/reject")
    AdminCourseVisibilityRequestResponse reject(
            @PathVariable Long requestId,
            @Valid @RequestBody RejectContentRequest request,
            Authentication authentication) {
        return visibilityRequests.reject(currentUser(authentication), requestId, request.reason());
    }

    private User currentUser(Authentication authentication) {
        return (User) authentication.getPrincipal();
    }
}
