package com.learne.backend.monetization.controller;

import com.learne.backend.domain.auth.User;
import com.learne.backend.monetization.dto.SubscriptionSummaryResponse;
import com.learne.backend.monetization.service.StudentPlanUpgradeService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/subscriptions")
class StudentPlanUpgradeController {
    private final StudentPlanUpgradeService studentPlanUpgradeService;

    StudentPlanUpgradeController(StudentPlanUpgradeService studentPlanUpgradeService) {
        this.studentPlanUpgradeService = studentPlanUpgradeService;
    }

    @PostMapping("/{subscriptionId}/upgrade-now")
    SubscriptionSummaryResponse upgradeNow(@PathVariable Long subscriptionId, Authentication authentication) {
        return studentPlanUpgradeService.upgradeNow((User) authentication.getPrincipal(), subscriptionId);
    }
}
