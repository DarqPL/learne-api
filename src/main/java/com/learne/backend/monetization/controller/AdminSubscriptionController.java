package com.learne.backend.monetization.controller;

import com.learne.backend.domain.auth.User;
import com.learne.backend.monetization.dto.AdminCancelSubscriptionRequest;
import com.learne.backend.monetization.dto.AdminPlanAssignmentPreviewRequest;
import com.learne.backend.monetization.dto.AdminPlanAssignmentPreviewResponse;
import com.learne.backend.monetization.dto.AdminPlanAssignmentRequest;
import com.learne.backend.monetization.dto.AdminStudentPlanHistoryResponse;
import com.learne.backend.monetization.service.AdminSubscriptionService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/students/{userId}/subscriptions")
public class AdminSubscriptionController {
    private final AdminSubscriptionService adminSubscriptionService;

    public AdminSubscriptionController(AdminSubscriptionService adminSubscriptionService) {
        this.adminSubscriptionService = adminSubscriptionService;
    }

    @PostMapping("/preview")
    public AdminPlanAssignmentPreviewResponse preview(
            @PathVariable Long userId,
            @RequestBody AdminPlanAssignmentPreviewRequest request) {
        return adminSubscriptionService.preview(userId, request);
    }

    @PostMapping
    public AdminStudentPlanHistoryResponse assign(
            @PathVariable Long userId,
            @RequestBody AdminPlanAssignmentRequest request,
            @AuthenticationPrincipal User admin) {
        return adminSubscriptionService.assign(userId, request, admin);
    }

    @PostMapping("/{subscriptionId}/cancel")
    public AdminStudentPlanHistoryResponse cancel(
            @PathVariable Long userId,
            @PathVariable Long subscriptionId,
            @RequestBody AdminCancelSubscriptionRequest request,
            @AuthenticationPrincipal User admin) {
        return adminSubscriptionService.cancel(userId, subscriptionId, request.reason(), admin);
    }
}
