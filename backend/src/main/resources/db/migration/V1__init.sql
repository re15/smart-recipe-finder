CREATE TABLE users (
    id             BIGSERIAL PRIMARY KEY,
    email          VARCHAR(255) NOT NULL UNIQUE,
    password_hash  VARCHAR(100) NOT NULL,
    display_name   VARCHAR(100) NOT NULL,
    assume_staples BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- What the user has at home. "normalized" is the matching key (lower case, singular, synonyms resolved).
CREATE TABLE pantry_items (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name       VARCHAR(100) NOT NULL,
    normalized VARCHAR(100) NOT NULL,
    added_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (user_id, normalized)
);

-- The user's own recipes, matched against the pantry alongside TheMealDB's.
CREATE TABLE user_recipes (
    id           BIGSERIAL PRIMARY KEY,
    owner_id     BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    title        VARCHAR(200) NOT NULL,
    category     VARCHAR(60),
    area         VARCHAR(60),
    instructions TEXT         NOT NULL DEFAULT '',
    minutes      INT CHECK (minutes IS NULL OR minutes BETWEEN 1 AND 2880),
    servings     INT CHECK (servings IS NULL OR servings BETWEEN 1 AND 100),
    image_url    VARCHAR(1000),
    source_url   VARCHAR(1000),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_user_recipes_owner ON user_recipes (owner_id);

CREATE TABLE user_recipe_ingredients (
    recipe_id BIGINT       NOT NULL REFERENCES user_recipes (id) ON DELETE CASCADE,
    position  INT          NOT NULL,
    name      VARCHAR(100) NOT NULL,
    measure   VARCHAR(100),
    PRIMARY KEY (recipe_id, position)
);

-- recipe_ref is "mealdb:52772" or "mine:12". The snapshot (JSON) keeps favourites readable
-- when TheMealDB is unreachable.
CREATE TABLE favourites (
    user_id    BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    recipe_ref VARCHAR(40)  NOT NULL,
    title      VARCHAR(200) NOT NULL,
    thumb_url  VARCHAR(1000),
    snapshot   TEXT,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, recipe_ref)
);

CREATE TABLE recently_viewed (
    user_id    BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    recipe_ref VARCHAR(40)  NOT NULL,
    title      VARCHAR(200) NOT NULL,
    thumb_url  VARCHAR(1000),
    viewed_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, recipe_ref)
);
CREATE INDEX idx_recently_viewed ON recently_viewed (user_id, viewed_at DESC);

-- One row per ingredient: adding the same ingredient from two recipes merges the measures.
CREATE TABLE shopping_items (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name       VARCHAR(100) NOT NULL,
    normalized VARCHAR(100) NOT NULL,
    measures   VARCHAR(500),
    for_recipes VARCHAR(500),
    aisle      VARCHAR(30)  NOT NULL,
    checked    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (user_id, normalized)
);
