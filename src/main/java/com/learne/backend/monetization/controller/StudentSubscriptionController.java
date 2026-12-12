package com.learne.backend.monetization.controller;

import com.learne.backend.domain.auth.User;
import com.learne.backend.monetization.dto.SubscriptionSummaryResponse;
import com.learne.backend.monetization.service.StudentSubscriptionSummaryService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/subscription")
class StudentSubscriptionController {
    private final StudentSubscriptionSummaryService subscriptionSummaryService;

    StudentSubscriptionController(StudentSubscriptionSummaryService subscriptionSummaryService) {
        this.subscriptionSummaryService = subscriptionSummaryService;
    }

    @GetMapping
    SubscriptionSummaryResponse summary(Authentication authentication) {
        return subscriptionSummaryService.summary((User) authentication.getPrincipal());
    }
}
