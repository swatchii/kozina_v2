CREATE TABLE community_challenges (
    id bigserial PRIMARY KEY,
    author_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title varchar(120) NOT NULL CHECK (length(trim(title)) BETWEEN 3 AND 120),
    description varchar(1000) NOT NULL,
    servings integer NOT NULL CHECK (servings BETWEEN 1 AND 24),
    cook_minutes integer NOT NULL CHECK (cook_minutes BETWEEN 1 AND 480),
    target_cost_centimes bigint NOT NULL CHECK (target_cost_centimes BETWEEN 0 AND 100000000),
    video_url varchar(500),
    hidden boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE challenge_ingredients (
    challenge_id bigint NOT NULL REFERENCES community_challenges(id) ON DELETE CASCADE,
    position smallint NOT NULL CHECK (position BETWEEN 0 AND 39),
    content varchar(300) NOT NULL CHECK (length(trim(content)) > 0),
    PRIMARY KEY (challenge_id, position)
);
CREATE TABLE challenge_steps (
    challenge_id bigint NOT NULL REFERENCES community_challenges(id) ON DELETE CASCADE,
    position smallint NOT NULL CHECK (position BETWEEN 0 AND 29),
    content varchar(600) NOT NULL CHECK (length(trim(content)) > 0),
    PRIMARY KEY (challenge_id, position)
);
CREATE TABLE challenge_trials (
    id bigserial PRIMARY KEY,
    challenge_id bigint NOT NULL REFERENCES community_challenges(id) ON DELETE CASCADE,
    user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    rating integer NOT NULL CHECK (rating BETWEEN 1 AND 5),
    cost_centimes bigint NOT NULL CHECK (cost_centimes BETWEEN 0 AND 100000000),
    servings integer NOT NULL CHECK (servings BETWEEN 1 AND 24),
    note varchar(1000) NOT NULL,
    video_url varchar(500),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (challenge_id, user_id)
);
CREATE INDEX challenge_feed_idx ON community_challenges(created_at DESC, id DESC) WHERE hidden = false;
CREATE INDEX challenge_author_idx ON community_challenges(author_id);
CREATE INDEX challenge_search_idx ON community_challenges USING gin(to_tsvector('simple', title || ' ' || description));
CREATE INDEX trial_feed_idx ON challenge_trials(challenge_id, created_at DESC, id DESC);
CREATE INDEX trial_user_idx ON challenge_trials(user_id);
