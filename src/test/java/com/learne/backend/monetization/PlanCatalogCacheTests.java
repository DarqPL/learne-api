package com.learne.backend.monetization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;

import com.learne.backend.cache.CacheInvalidationService;
import com.learne.backend.monetization.enums.PlanCode;
import com.learne.backend.monetization.repository.PlanCatalogRepository;
import com.learne.backend.monetization.service.PlanCatalogProperties;
import com.learne.backend.monetization.service.PlanCatalogSeeder;
import com.learne.backend.monetization.service.PlanCatalogService;
import com.learne.backend.testsupport.TestDatabaseCleaner;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.NestedTestConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@ActiveProfiles("test")
@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "app.monetization.plans.vip-price-vnd=200000",
        "app.monetization.plans.pro-price-vnd=500000",
        "app.monetization.plans.pro-plus-price-vnd=350000"
})
class PlanCatalogCacheTests {
    private static final long MIN_PRICE_VND = 1_000L;
    private static final long MAX_PRICE_VND = 100_000_000L;

    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private CacheManager cacheManager;
    @Autowired private PlanCatalogSeeder planCatalogSeeder;
    @Autowired private PlanCatalogService planCatalogService;
    @Autowired private CacheInvalidationService cacheInvalidationService;
    @Autowired private PlanCatalogProperties planCatalogProperties;

    @BeforeEach
    void setUp() {
        TestDatabaseCleaner.clean(jdbcTemplate, cacheManager);
        if (configuredPricesAreValid()) {
            planCatalogSeeder.seed();
        }
    }

    @Test
    void seedIsIdempotentAndUsesConfiguredPrices() {
        planCatalogSeeder.seed();
        planCatalogSeeder.seed();

        Integer count = jdbcTemplate.queryForObject("select count(*) from plan_catalog", Integer.class);
        Long vipPrice = jdbcTemplate.queryForObject(
                "select price_vnd from plan_catalog where plan_code = 'VIP'", Long.class);

        assertThat(count).isEqualTo(3);
        assertThat(vipPrice).isEqualTo(200_000L);
    }

    @Test
    void catalogReadsAreCachedUntilEviction() {
        assertThat(vipPrice(planCatalogService.list())).isEqualTo(200_000L);

        jdbcTemplate.update(
                "update plan_catalog set price_vnd = 999000, updated_at = now() where plan_code = 'VIP'");

        assertThat(vipPrice(planCatalogService.list())).isEqualTo(200_000L);

        cacheInvalidationService.evictPlanCatalog();

        assertThat(vipPrice(planCatalogService.list())).isEqualTo(999_000L);
    }

    @Nested
    @NestedTestConfiguration(NestedTestConfiguration.EnclosingConfiguration.OVERRIDE)
    @ActiveProfiles("test")
    @AutoConfigureMockMvc
    @SpringBootTest(properties = {
            "app.monetization.plans.vip-price-vnd=0",
            "app.monetization.plans.pro-price-vnd=500000",
            "app.monetization.plans.pro-plus-price-vnd=350000"
    })
    class InvalidSeedPriceTests {
        @MockitoSpyBean private PlanCatalogRepository planCatalogRepository;

        @Test
        void invalidSeedPriceFailsFast() {
            jdbcTemplate.update("delete from plan_catalog");

            assertThatThrownBy(() -> planCatalogSeeder.seed())
                    .isInstanceOf(IllegalStateException.class);
            verify(planCatalogRepository).existsById(PlanCode.VIP);
        }
    }

    private Long vipPrice(List<PlanCatalogService.PlanCatalogItem> items) {
        return items.stream()
                .filter(item -> item.planCode() == PlanCode.VIP)
                .map(PlanCatalogService.PlanCatalogItem::priceVnd)
                .findFirst()
                .orElseThrow();
    }

    private boolean configuredPricesAreValid() {
        return inBounds(planCatalogProperties.vipPriceVnd())
                && inBounds(planCatalogProperties.proPriceVnd())
                && inBounds(planCatalogProperties.proPlusPriceVnd());
    }

    private boolean inBounds(Long price) {
        return price != null && price >= MIN_PRICE_VND && price <= MAX_PRICE_VND;
    }
}
