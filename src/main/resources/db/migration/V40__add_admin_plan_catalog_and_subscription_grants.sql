CREATE TABLE plan_catalog (
    plan_code VARCHAR(32) NOT NULL,
    price_vnd BIGINT NOT NULL,
    updated_by BIGINT,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT plan_catalog_pkey PRIMARY KEY (plan_code),
    CONSTRAINT plan_catalog_plan_code_check CHECK (plan_code IN ('VIP', 'PRO', 'PRO_PLUS')),
    CONSTRAINT plan_catalog_price_vnd_check CHECK (price_vnd BETWEEN 1000 AND 100000000),
    CONSTRAINT plan_catalog_updated_by_fk
        FOREIGN KEY (updated_by) REFERENCES users(id) ON DELETE SET NULL
);

CREATE TABLE plan_price_history (
    id BIGSERIAL PRIMARY KEY,
    plan_code VARCHAR(32) NOT NULL,
    old_price_vnd BIGINT NOT NULL,
    new_price_vnd BIGINT NOT NULL,
    reason VARCHAR(500) NOT NULL,
    changed_by BIGINT,
    changed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT plan_price_history_plan_code_fk
        FOREIGN KEY (plan_code) REFERENCES plan_catalog(plan_code) ON DELETE RESTRICT,
    CONSTRAINT plan_price_history_changed_by_fk
        FOREIGN KEY (changed_by) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT plan_price_history_old_price_vnd_check CHECK (old_price_vnd BETWEEN 1000 AND 100000000),
    CONSTRAINT plan_price_history_new_price_vnd_check CHECK (new_price_vnd BETWEEN 1000 AND 100000000),
    CONSTRAINT plan_price_history_prices_differ_check CHECK (old_price_vnd <> new_price_vnd)
);

CREATE INDEX idx_plan_price_history_plan_changed_at
    ON plan_price_history(plan_code, changed_at DESC);

ALTER TABLE orders ADD COLUMN upgrade_now BOOLEAN NOT NULL DEFAULT false;

ALTER TABLE orders
    ADD CONSTRAINT orders_upgrade_now_plan_check
        CHECK (NOT upgrade_now OR order_type = 'PLAN_SUBSCRIPTION');

ALTER TABLE subscriptions
    ALTER COLUMN order_id DROP NOT NULL;

ALTER TABLE subscriptions ADD COLUMN source VARCHAR(32) NOT NULL DEFAULT 'PURCHASE';
ALTER TABLE subscriptions ADD COLUMN granted_by BIGINT;
ALTER TABLE subscriptions ADD COLUMN grant_reason VARCHAR(500);
ALTER TABLE subscriptions ADD COLUMN cancelled_by BIGINT;
ALTER TABLE subscriptions ADD COLUMN cancelled_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE subscriptions ADD COLUMN cancel_reason VARCHAR(500);
ALTER TABLE subscriptions ADD COLUMN original_starts_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE subscriptions ADD COLUMN original_ends_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE subscriptions ADD COLUMN activated_early_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE subscriptions ADD COLUMN activated_early_by BIGINT;

ALTER TABLE subscriptions
    ADD CONSTRAINT subscriptions_source_check
        CHECK (source IN ('PURCHASE', 'ADMIN_GRANT'));

ALTER TABLE subscriptions
    ADD CONSTRAINT subscriptions_source_reference_check
        CHECK (
            (source = 'PURCHASE' AND order_id IS NOT NULL)
            OR (source = 'ADMIN_GRANT' AND order_id IS NULL)
        );

ALTER TABLE subscriptions
    ADD CONSTRAINT subscriptions_early_activation_check
        CHECK (
            (activated_early_at IS NULL
                AND original_starts_at IS NULL
                AND original_ends_at IS NULL
                AND activated_early_by IS NULL)
            OR
            (activated_early_at IS NOT NULL
                AND original_starts_at IS NOT NULL
                AND original_ends_at IS NOT NULL
                AND activated_early_by IS NOT NULL)
        );

ALTER TABLE subscriptions
    ADD CONSTRAINT subscriptions_granted_by_fk
        FOREIGN KEY (granted_by) REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE subscriptions
    ADD CONSTRAINT subscriptions_cancelled_by_fk
        FOREIGN KEY (cancelled_by) REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE subscriptions
    ADD CONSTRAINT subscriptions_activated_early_by_fk
        FOREIGN KEY (activated_early_by) REFERENCES users(id) ON DELETE SET NULL;

CREATE INDEX idx_subscriptions_user_starts_at
    ON subscriptions(user_id, starts_at, id);
