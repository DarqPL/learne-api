package com.learne.backend.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class CacheInvalidationService {
    private static final Logger log = LoggerFactory.getLogger(CacheInvalidationService.class);

    private final CacheManager cacheManager;
    private final CatalogCacheVersionService catalogCacheVersionService;
    private final ObservedCacheMetrics observedCacheMetrics;

    public CacheInvalidationService(CacheManager cacheManager,
                                    CatalogCacheVersionService catalogCacheVersionService,
                                    ObservedCacheMetrics observedCacheMetrics) {
        this.cacheManager = cacheManager;
        this.catalogCacheVersionService = catalogCacheVersionService;
        this.observedCacheMetrics = observedCacheMetrics;
    }

    public void evictStudentLearning(Long studentId) {
        String dashboardKey = CacheKeySupport.studentDashboard(studentId);
        String accessKey = CacheKeySupport.courseAccess(studentId);

        afterCommit(() -> {
            evict(CacheNames.STUDENT_DASHBOARD, dashboardKey);
            clear(CacheNames.STUDENT_CATALOG);
            evict(CacheNames.COURSE_ACCESS, accessKey);
        });
    }

    public void evictAccessForStudent(Long studentId) {
        String accessKey = CacheKeySupport.courseAccess(studentId);

        afterCommit(() -> {
            evict(CacheNames.COURSE_ACCESS, accessKey);
            clear(CacheNames.STUDENT_CATALOG);
        });
    }

    public void evictTeacherDashboard(Long teacherId) {
        String dashboardKey = CacheKeySupport.teacherDashboard(teacherId);

        afterCommit(() -> evict(CacheNames.TEACHER_DASHBOARD, dashboardKey));
    }

    public void evictAdminDashboard() {
        afterCommit(() -> evict(CacheNames.ADMIN_DASHBOARD, CacheKeySupport.adminDashboard()));
    }

    public void evictLeaderboard() {
        afterCommit(() -> {
            clear(CacheNames.LEADERBOARD);
            clear(CacheNames.STUDENT_DASHBOARD);
        });
    }

    public void evictPlanCatalog() {
        afterCommit(() -> clear(CacheNames.PLAN_CATALOG));
    }

    public void evictGlobalCourseCatalog() {
        afterCommit(() -> {
            clear(CacheNames.STUDENT_CATALOG);
            clear(CacheNames.STUDENT_COURSE_DETAIL);
            long nextVersion = catalogCacheVersionService.bumpVersion();
            log.info("Bumped course catalog cache version to {}", nextVersion);
        });
    }

    public void evictGlobalCourseVisibilityChange() {
        afterCommit(() -> {
            clear(CacheNames.STUDENT_CATALOG);
            clear(CacheNames.STUDENT_COURSE_DETAIL);
            clear(CacheNames.STUDENT_DASHBOARD);
            long nextVersion = catalogCacheVersionService.bumpVersion();
            log.info("Bumped course catalog cache version to {} after course visibility change", nextVersion);
        });
    }

    public void evictGlobalCourseCatalogCaches() {
        afterCommit(() -> {
            clear(CacheNames.STUDENT_CATALOG);
            clear(CacheNames.STUDENT_COURSE_DETAIL);
        });
    }

    /** Audio facade calls this after its transaction proxy returns, never from afterCommit. */
    public void evictContentAfterAudioCommit(Long teacherId) {
        bestEffort("teacher dashboard", () -> evict(CacheNames.TEACHER_DASHBOARD,
                CacheKeySupport.teacherDashboard(teacherId)));
        bestEffort("student catalog", () -> clear(CacheNames.STUDENT_CATALOG));
        bestEffort("student course detail", () -> clear(CacheNames.STUDENT_COURSE_DETAIL));
        bestEffort("catalog version", () -> catalogCacheVersionService.bumpVersion());
        bestEffort("admin dashboard", () -> evict(CacheNames.ADMIN_DASHBOARD, CacheKeySupport.adminDashboard()));
    }

    private void bestEffort(String action, Runnable operation) {
        try {
            operation.run();
        } catch (RuntimeException exception) {
            log.warn("Audio post-commit {} invalidation failed ({})", action, exception.getClass().getSimpleName());
        }
    }

    private void evict(String cacheName, Object key) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache != null) {
            if (cache.evictIfPresent(key)) {
                observedCacheMetrics.recordEviction(cacheName, "keyed");
            }
        }
    }

    private void clear(String cacheName) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache != null) {
            if (cache.invalidate()) {
                observedCacheMetrics.recordEviction(cacheName, "full");
            }
        }
    }

    private void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}
