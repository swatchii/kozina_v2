CREATE TABLE household_expenses (
    id uuid PRIMARY KEY,
    household_id bigint NOT NULL REFERENCES households(id) ON DELETE CASCADE,
    recorded_by bigint NOT NULL REFERENCES users(id),
    idempotency_key uuid NOT NULL,
    source_key varchar(160) NOT NULL,
    kind varchar(20) NOT NULL CHECK (kind IN ('SHOPPING','DINING')),
    amount_centimes bigint NOT NULL CHECK (amount_centimes BETWEEN 0 AND 1000000000),
    currency varchar(3) NOT NULL,
    quantity numeric(12,3) NOT NULL CHECK (quantity>0),
    unit varchar(8) NOT NULL,
    occurred_on date NOT NULL,
    description varchar(240) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    voided_at timestamptz,
    UNIQUE(recorded_by,idempotency_key)
);
CREATE INDEX household_expenses_budget_idx ON household_expenses(household_id,currency,occurred_on) WHERE voided_at IS NULL;
CREATE INDEX household_expenses_source_idx ON household_expenses(household_id,source_key) WHERE voided_at IS NULL;
ALTER TABLE grocery_baskets ADD COLUMN meal_plan_id bigint REFERENCES meal_plans(id) ON DELETE CASCADE;
CREATE UNIQUE INDEX grocery_baskets_user_plan_idx ON grocery_baskets(user_id,meal_plan_id) WHERE meal_plan_id IS NOT NULL;
-- Existing baskets remain available as legacy snapshots; new baskets require a meal plan.
