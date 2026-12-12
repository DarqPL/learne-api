package com.learne.backend.monetization.service;

import com.learne.backend.cache.CacheNames;
import com.learne.backend.monetization.entity.PlanCatalog;
import com.learne.backend.monetization.enums.PlanCode;
import com.learne.backend.monetization.repository.PlanCatalogRepository;
import com.learne.backend.shared.api.ApiException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class PlanCatalogService {
    private static final long MIN_PRICE_VND = 1_000L;
    private static final long MAX_PRICE_VND = 100_000_000L;

    private final PlanCatalogRepository planCatalogRepository;
    private final PlanCatalogProperties properties;

    public PlanCatalogService(PlanCatalogRepository planCatalogRepository, PlanCatalogProperties properties) {
        this.planCatalogRepository = planCatalogRepository;
        this.properties = properties;
    }

    @Cacheable(cacheNames = CacheNames.PLAN_CATALOG, key = "#planCode")
    public PlanCatalogItem get(PlanCode planCode) {
        return planCatalogRepository.findById(planCode)
                .map(row -> item(planCode, row.getPriceVnd()))
                .orElseGet(() -> fallback(planCode));
    }

    @Cacheable(cacheNames = CacheNames.PLAN_CATALOG, key = "'all'")
    public List<PlanCatalogItem> list() {
        Map<PlanCode, PlanCatalog> rows = planCatalogRepository.findAll().stream()
                .collect(Collectors.toMap(PlanCatalog::getPlanCode, Function.identity()));
        return Arrays.stream(PlanCode.values())
                .map(planCode -> {
                    PlanCatalog row = rows.get(planCode);
                    return row == null ? fallback(planCode) : item(planCode, row.getPriceVnd());
                })
                .toList();
    }

    private PlanCatalogItem item(PlanCode planCode, Long priceVnd) {
        return new PlanCatalogItem(planCode, planName(planCode), priceVnd);
    }

    private PlanCatalogItem fallback(PlanCode planCode) {
        Long price = switch (planCode) {
            case VIP -> properties.vipPriceVnd();
            case PRO -> properties.proPriceVnd();
            case PRO_PLUS -> properties.proPlusPriceVnd();
        };
        if (price == null || price < MIN_PRICE_VND || price > MAX_PRICE_VND) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Plan price is not configured.");
        }
        return item(planCode, price);
    }

    private String planName(PlanCode planCode) {
        return switch (planCode) {
            case VIP -> "VIP Plan";
            case PRO -> "PRO Plan";
            case PRO_PLUS -> "PRO_PLUS Plan";
        };
    }

    public record PlanCatalogItem(PlanCode planCode, String name, Long priceVnd) {
    }
}
