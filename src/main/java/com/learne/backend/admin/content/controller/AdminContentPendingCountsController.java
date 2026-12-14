package com.learne.backend.admin.content.controller;

import com.learne.backend.admin.content.dto.AdminContentPendingCountsResponse;
import com.learne.backend.admin.content.service.AdminContentPendingCountsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/content")
class AdminContentPendingCountsController {
    private final AdminContentPendingCountsService pendingCounts;

    AdminContentPendingCountsController(AdminContentPendingCountsService pendingCounts) {
        this.pendingCounts = pendingCounts;
    }

    @GetMapping("/pending-counts")
    AdminContentPendingCountsResponse pendingCounts() {
        return pendingCounts.pendingCounts();
    }
}
