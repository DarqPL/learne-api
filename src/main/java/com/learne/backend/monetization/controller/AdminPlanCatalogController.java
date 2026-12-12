package com.learne.backend.monetization.controller;

import com.learne.backend.domain.auth.User;
import com.learne.backend.monetization.dto.PlanCatalogResponse;
import com.learne.backend.monetization.dto.PlanPriceHistoryResponse;
import com.learne.backend.monetization.dto.UpdatePlanPriceRequest;
import com.learne.backend.monetization.enums.PlanCode;
import com.learne.backend.monetization.service.AdminPlanCatalogService;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/plans")
public class AdminPlanCatalogController {
    private final AdminPlanCatalogService adminPlanCatalogService;

    public AdminPlanCatalogController(AdminPlanCatalogService adminPlanCatalogService) {
        this.adminPlanCatalogService = adminPlanCatalogService;
    }

    @GetMapping
    public List<PlanCatalogResponse> list() {
        return adminPlanCatalogService.list();
    }

    @PutMapping("/{planCode}")
    public PlanCatalogResponse update(@AuthenticationPrincipal User admin,
                                      @PathVariable PlanCode planCode,
                                      @RequestBody UpdatePlanPriceRequest request) {
        return adminPlanCatalogService.update(planCode, request.priceVnd(), request.reason(), admin);
    }

    @GetMapping("/{planCode}/price-history")
    public List<PlanPriceHistoryResponse> history(@PathVariable PlanCode planCode,
                                                  @RequestParam(defaultValue = "50") int limit) {
        return adminPlanCatalogService.history(planCode, limit);
    }
}
