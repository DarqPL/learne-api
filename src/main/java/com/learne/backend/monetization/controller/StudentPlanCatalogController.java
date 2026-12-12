package com.learne.backend.monetization.controller;

import com.learne.backend.monetization.dto.StudentPlanResponse;
import com.learne.backend.monetization.service.PlanCatalogService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/plans")
class StudentPlanCatalogController {
    private final PlanCatalogService planCatalogService;

    StudentPlanCatalogController(PlanCatalogService planCatalogService) {
        this.planCatalogService = planCatalogService;
    }

    @GetMapping
    List<StudentPlanResponse> list() {
        return planCatalogService.list().stream()
                .map(item -> new StudentPlanResponse(item.planCode(), item.name(), item.priceVnd()))
                .toList();
    }
}
