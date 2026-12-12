package com.learne.backend.monetization.service;

import com.learne.backend.monetization.enums.PlanCode;
import com.learne.backend.monetization.repository.PlanCatalogRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class PlanCatalogSeeder {
    private static final long MIN_PRICE_VND = 1_000L;
    private static final long MAX_PRICE_VND = 100_000_000L;
    private static final String INSERT_SQL = """
            INSERT INTO plan_catalog (plan_code, price_vnd, created_at, updated_at)
            VALUES (?, ?, now(), now())
            ON CONFLICT DO NOTHING
            """;

    private final PlanCatalogRepository planCatalogRepository;
    private final PlanCatalogProperties properties;
    private final JdbcTemplate jdbcTemplate;

    public PlanCatalogSeeder(PlanCatalogRepository planCatalogRepository,
                             PlanCatalogProperties properties,
                             JdbcTemplate jdbcTemplate) {
        this.planCatalogRepository = planCatalogRepository;
        this.properties = properties;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void seed() {
        for (PlanCode planCode : PlanCode.values()) {
            if (planCatalogRepository.existsById(planCode)) {
                continue;
            }
            jdbcTemplate.update(INSERT_SQL, planCode.name(), configuredPrice(planCode));
        }
    }

    private long configuredPrice(PlanCode planCode) {
        Long priceVnd = switch (planCode) {
            case VIP -> properties.vipPriceVnd();
            case PRO -> properties.proPriceVnd();
            case PRO_PLUS -> properties.proPlusPriceVnd();
        };
        if (priceVnd == null || priceVnd < MIN_PRICE_VND || priceVnd > MAX_PRICE_VND) {
            throw new IllegalStateException("Plan price for " + planCode + " must be between "
                    + MIN_PRICE_VND + " and " + MAX_PRICE_VND + " VND.");
        }
        return priceVnd;
    }
}
