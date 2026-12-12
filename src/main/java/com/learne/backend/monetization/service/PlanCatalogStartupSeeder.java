package com.learne.backend.monetization.service;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class PlanCatalogStartupSeeder implements ApplicationRunner {
    private final PlanCatalogSeeder planCatalogSeeder;

    public PlanCatalogStartupSeeder(PlanCatalogSeeder planCatalogSeeder) {
        this.planCatalogSeeder = planCatalogSeeder;
    }

    @Override
    public void run(ApplicationArguments args) {
        planCatalogSeeder.seed();
    }
}
