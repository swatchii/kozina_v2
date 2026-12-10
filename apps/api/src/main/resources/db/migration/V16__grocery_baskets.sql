-- V16: standalone groceries budget baskets (independent of meal plans)

CREATE TABLE IF NOT EXISTS grocery_baskets (
    id                      BIGSERIAL PRIMARY KEY,
    user_id                 BIGINT NOT NULL REFERENCES users(id),
    name                    VARCHAR(120),
    budget_centimes         BIGINT NOT NULL,
    currency                VARCHAR(3) NOT NULL DEFAULT 'MAD',
    estimated_total_centimes BIGINT NOT NULL DEFAULT 0,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_grocery_baskets_user ON grocery_baskets(user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS grocery_basket_items (
    id                      BIGSERIAL PRIMARY KEY,
    basket_id               BIGINT NOT NULL REFERENCES grocery_baskets(id) ON DELETE CASCADE,
    product_id              BIGINT REFERENCES products(id),
    ingredient_id           BIGINT REFERENCES ingredients(id),
    name                    VARCHAR(160) NOT NULL,
    category                VARCHAR(40) NOT NULL DEFAULT 'OTHER',
    unit                    VARCHAR(16) NOT NULL DEFAULT 'PIECE',
    pack_size               NUMERIC(12,3) NOT NULL DEFAULT 1,
    packs                   INT NOT NULL DEFAULT 1,
    purchase_qty            NUMERIC(12,3) NOT NULL DEFAULT 1,
    unit_price_centimes     BIGINT,
    line_total_centimes     BIGINT NOT NULL DEFAULT 0,
    priced                  BOOLEAN NOT NULL DEFAULT TRUE,
    estimated_price         BOOLEAN NOT NULL DEFAULT FALSE,
    image_slug              VARCHAR(160),
    purchased               BOOLEAN NOT NULL DEFAULT FALSE,
    sort_order              INT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_grocery_basket_items_basket ON grocery_basket_items(basket_id, sort_order);
