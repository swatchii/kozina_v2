-- Immutable, user-owned checkout snapshots. Prices are always calculated on the server.
CREATE TABLE meal_quotes (
    id uuid PRIMARY KEY,
    user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    recipe_id bigint NOT NULL REFERENCES recipes(id),
    expires_at timestamptz NOT NULL,
    snapshot jsonb NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX meal_quotes_user_expiry_idx ON meal_quotes(user_id,expires_at);
CREATE TABLE meal_orders (
    id uuid PRIMARY KEY,
    user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    quote_id uuid NOT NULL UNIQUE REFERENCES meal_quotes(id),
    idempotency_key uuid NOT NULL,
    fingerprint varchar(180) NOT NULL,
    status varchar(30) NOT NULL CHECK (status IN ('SANDBOX_PAID','SANDBOX_DECLINED')),
    total_centimes bigint NOT NULL CHECK (total_centimes>=0),
    snapshot jsonb NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE(user_id,idempotency_key)
);
CREATE INDEX meal_orders_user_created_idx ON meal_orders(user_id,created_at DESC,id DESC);
