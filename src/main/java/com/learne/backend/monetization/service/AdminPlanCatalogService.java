package com.learne.backend.monetization.service;

import com.learne.backend.cache.CacheInvalidationService;
import com.learne.backend.domain.auth.User;
import com.learne.backend.monetization.dto.PlanCatalogResponse;
import com.learne.backend.monetization.dto.PlanPriceHistoryResponse;
import com.learne.backend.monetization.entity.PlanCatalog;
import com.learne.backend.monetization.entity.PlanPriceHistory;
import com.learne.backend.monetization.enums.PlanCode;
import com.learne.backend.monetization.repository.PlanCatalogRepository;
import com.learne.backend.monetization.repository.PlanPriceHistoryRepository;
import com.learne.backend.shared.api.ApiException;
import java.util.Comparator;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminPlanCatalogService {
    private static final long MIN_PRICE_VND = 1_000L;
    private static final long MAX_PRICE_VND = 100_000_000L;
    private static final int MIN_REASON_LENGTH = 3;
    private static final int MAX_REASON_LENGTH = 500;
    private static final int DEFAULT_HISTORY_LIMIT = 50;
    private static final List<PlanCode> DISPLAY_ORDER = List.of(PlanCode.VIP, PlanCode.PRO, PlanCode.PRO_PLUS);

    private final PlanCatalogRepository planCatalogRepository;
    private final PlanPriceHistoryRepository planPriceHistoryRepository;
    private final CacheInvalidationService cacheInvalidationService;

    public AdminPlanCatalogService(PlanCatalogRepository planCatalogRepository,
                                   PlanPriceHistoryRepository planPriceHistoryRepository,
                                   CacheInvalidationService cacheInvalidationService) {
        this.planCatalogRepository = planCatalogRepository;
        this.planPriceHistoryRepository = planPriceHistoryRepository;
        this.cacheInvalidationService = cacheInvalidationService;
    }

    @Transactional(readOnly = true)
    public List<PlanCatalogResponse> list() {
        return planCatalogRepository.findAll().stream()
                .sorted(Comparator.comparingInt(row -> DISPLAY_ORDER.indexOf(row.getPlanCode())))
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public PlanCatalogResponse update(PlanCode planCode, Long priceVnd, String reason, User admin) {
        validatePrice(priceVnd);
        String normalizedReason = validateReason(reason);

        PlanCatalog row = planCatalogRepository.findForUpdate(planCode)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Plan not found."));
        if (row.getPriceVnd().equals(priceVnd)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Price is unchanged.");
        }

        PlanPriceHistory history = new PlanPriceHistory();
        history.setPlanCode(planCode);
        history.setOldPriceVnd(row.getPriceVnd());
        history.setNewPriceVnd(priceVnd);
        history.setReason(normalizedReason);
        history.setChangedBy(admin);
        planPriceHistoryRepository.save(history);

        row.setPriceVnd(priceVnd);
        row.setUpdatedBy(admin);
        planCatalogRepository.saveAndFlush(row);

        cacheInvalidationService.evictPlanCatalog();
        return toResponse(row);
    }

    @Transactional(readOnly = true)
    public List<PlanPriceHistoryResponse> history(PlanCode planCode, int limit) {
        int normalizedLimit = Math.max(1, Math.min(limit, DEFAULT_HISTORY_LIMIT));
        return planPriceHistoryRepository.findTop50ByPlanCodeOrderByChangedAtDesc(planCode).stream()
                .sorted(Comparator.comparing(PlanPriceHistory::getChangedAt).reversed()
                        .thenComparing(PlanPriceHistory::getId, Comparator.reverseOrder()))
                .limit(normalizedLimit)
                .map(this::toResponse)
                .toList();
    }

    private void validatePrice(Long priceVnd) {
        if (priceVnd == null || priceVnd < MIN_PRICE_VND || priceVnd > MAX_PRICE_VND) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Price must be between " + MIN_PRICE_VND + " and " + MAX_PRICE_VND + " VND.");
        }
    }

    private String validateReason(String reason) {
        String normalizedReason = reason == null ? "" : reason.trim();
        if (normalizedReason.length() < MIN_REASON_LENGTH || normalizedReason.length() > MAX_REASON_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Reason must be between " + MIN_REASON_LENGTH + " and " + MAX_REASON_LENGTH + " characters.");
        }
        return normalizedReason;
    }

    private PlanCatalogResponse toResponse(PlanCatalog row) {
        User updatedBy = row.getUpdatedBy();
        return new PlanCatalogResponse(
                row.getPlanCode(),
                planName(row.getPlanCode()),
                row.getPriceVnd(),
                row.getUpdatedAt(),
                updatedBy == null ? null : updatedBy.getFullName());
    }

    private PlanPriceHistoryResponse toResponse(PlanPriceHistory history) {
        User changedBy = history.getChangedBy();
        return new PlanPriceHistoryResponse(
                history.getId(),
                history.getPlanCode(),
                history.getOldPriceVnd(),
                history.getNewPriceVnd(),
                history.getReason(),
                changedBy == null ? null : changedBy.getFullName(),
                history.getChangedAt());
    }

    private String planName(PlanCode planCode) {
        return switch (planCode) {
            case VIP -> "VIP Plan";
            case PRO -> "PRO Plan";
            case PRO_PLUS -> "PRO_PLUS Plan";
        };
    }
}
