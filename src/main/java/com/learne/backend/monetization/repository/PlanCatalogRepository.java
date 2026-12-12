package com.learne.backend.monetization.repository;

import com.learne.backend.monetization.entity.PlanCatalog;
import com.learne.backend.monetization.enums.PlanCode;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlanCatalogRepository extends JpaRepository<PlanCatalog, PlanCode> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select planCatalog from PlanCatalog planCatalog where planCatalog.planCode = :planCode")
    Optional<PlanCatalog> findForUpdate(@Param("planCode") PlanCode planCode);
}
