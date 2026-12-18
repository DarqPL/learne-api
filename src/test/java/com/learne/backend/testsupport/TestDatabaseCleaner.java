package com.learne.backend.testsupport;

import java.util.Objects;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.JdbcTemplate;

public final class TestDatabaseCleaner {
    private static final String[] DELETE_STATEMENTS = {
            "delete from course_pending_review_snapshots",
            "delete from course_cover_reviews",
            "delete from catalog_invalidation_outbox",
            "delete from course_submission_questions",
            "delete from user_notifications",
            "delete from course_submission_attempts",
            "delete from background_jobs",
            "delete from course_review_decisions",
            "delete from ai_feedback",
            "delete from ai_messages",
            "delete from ai_conversations",
            "delete from grammar_check_errors",
            "delete from grammar_checks",
            "delete from course_recommendation_items",
            "delete from course_recommendation_paths",
            "delete from placement_attempt_answers",
            "delete from placement_attempt_questions",
            "delete from placement_attempts",
            "delete from placement_preferences",
            "delete from learning_path_items",
            "delete from learning_paths",
            "delete from mistake_review_answers",
            "delete from mistake_review_session_questions",
            "delete from mistake_review_sessions",
            "delete from quiz_attempt_sessions",
            "delete from question_answers",
            "delete from quiz_attempts",
            "delete from learning_activities",
            "delete from user_stats",
            "delete from lesson_progress",
            "delete from ai_usage_events",
            "delete from vip_course_selections",
            "delete from subscriptions",
            "delete from course_entitlements",
            "delete from sepay_webhook_events",
            "delete from coupon_redemptions",
            "delete from coupon_teacher_scopes",
            "delete from coupon_course_scopes",
            "delete from coupon_product_scopes",
            "delete from coupons",
            "delete from order_items",
            "delete from orders",
            "delete from course_enrollments",
            "delete from question_options",
            "delete from questions",
            "delete from lessons",
            "delete from topics",
            "delete from course_visibility_requests",
            "delete from courses",
            "delete from teacher_profiles",
            "delete from password_reset_tokens",
            "delete from registration_otps",
            "delete from refresh_tokens",
            "delete from plan_price_history",
            "delete from plan_catalog",
            "delete from users"
    };

    private TestDatabaseCleaner() {
    }

    public static void clean(JdbcTemplate jdbcTemplate) {
        jdbcTemplate.update("update refresh_tokens set replaced_by_token_id = null");
        for (String statement : DELETE_STATEMENTS) {
            jdbcTemplate.update(statement);
        }
    }

    public static void clean(JdbcTemplate jdbcTemplate, CacheManager cacheManager) {
        clean(jdbcTemplate);
        cacheManager.getCacheNames().stream()
                .map(cacheManager::getCache)
                .filter(Objects::nonNull)
                .forEach(Cache::clear);
    }
}
