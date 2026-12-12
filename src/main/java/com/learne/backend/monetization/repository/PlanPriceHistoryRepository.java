package com.learne.backend.monetization.repository;

import com.learne.backend.monetization.entity.PlanPriceHistory;
import com.learne.backend.monetization.enums.PlanCode;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanPriceHistoryRepository extends JpaRepository<PlanPriceHistory, Long> {
    List<PlanPriceHistory> findTop50ByPlanCodeOrderByChangedAtDesc(PlanCode planCode);
}
