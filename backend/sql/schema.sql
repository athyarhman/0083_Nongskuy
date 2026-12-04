-- =====================================================================
-- Nongskuy - Skema Database PostgreSQL
-- ---------------------------------------------------------------------
-- 4 entitas utama : users, cafes, hangout_plans, plan_participants
-- Entitas pendukung: reviews, refresh_tokens
-- Semua relasi memakai foreign key sehingga integritas data terjaga.
-- =====================================================================

-- Menghapus objek lama agar skrip bisa dijalankan ulang (idempotent).
DROP TABLE IF EXISTS reviews CASCADE;
DROP TABLE IF EXISTS plan_participants CASCADE;
DROP TABLE IF EXISTS hangout_plans CASCADE;
DROP TABLE IF EXISTS cafes CASCADE;
DROP TABLE IF EXISTS refresh_tokens CASCADE;
DROP TABLE IF EXISTS users CASCADE;

DROP FUNCTION IF EXISTS set_updated_at() CASCADE;

-- ---------------------------------------------------------------------
-- Fungsi bantu: memperbarui kolom updated_at setiap kali baris diubah.
-- ---------------------------------------------------------------------
CREATE FUNCTION set_updated_at() RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- ---------------------------------------------------------------------
-- 1. USERS
-- ---------------------------------------------------------------------
CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    name          VARCHAR(100)  NOT NULL,
    email         VARCHAR(150)  NOT NULL UNIQUE,
    password_hash VARCHAR(255)  NOT NULL,
    phone         VARCHAR(25),
    bio           TEXT,
    avatar_url    TEXT,
    role          VARCHAR(20)   NOT NULL DEFAULT 'USER'
                  CHECK (role IN ('ADMIN', 'USER')),
    is_active     BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_users_role ON users (role);
CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ---------------------------------------------------------------------
-- 2. REFRESH TOKENS (untuk autentikasi JWT + rotasi refresh token)
-- ---------------------------------------------------------------------
CREATE TABLE refresh_tokens (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    jti        VARCHAR(80)  NOT NULL,
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ  NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);

-- ---------------------------------------------------------------------
-- 3. CAFES (data kafe di Yogyakarta, dipakai untuk fitur berbasis lokasi)
-- ---------------------------------------------------------------------
CREATE TABLE cafes (
    id           BIGSERIAL PRIMARY KEY,
    name         VARCHAR(150)     NOT NULL,
    address      TEXT             NOT NULL,
    district     VARCHAR(80),
    latitude     DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude    DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    price_range  VARCHAR(20)      NOT NULL DEFAULT 'MURAH'
                 CHECK (price_range IN ('MURAH', 'SEDANG', 'MAHAL')),
    open_time    TIME,
    close_time   TIME,
    facilities   TEXT,
    description  TEXT,
    photo_url    TEXT,
    rating_avg   NUMERIC(3, 2)    NOT NULL DEFAULT 0,
    rating_count INTEGER          NOT NULL DEFAULT 0,
    created_by   BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at   TIMESTAMPTZ      NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ      NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_cafes_name ON cafes (name);
CREATE INDEX idx_cafes_district ON cafes (district);
CREATE TRIGGER trg_cafes_updated_at
    BEFORE UPDATE ON cafes
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ---------------------------------------------------------------------
-- 4. HANGOUT_PLANS (ajakan nongkrong yang dibuat pengguna)
-- ---------------------------------------------------------------------
CREATE TABLE hangout_plans (
    id                BIGSERIAL PRIMARY KEY,
    title             VARCHAR(150) NOT NULL,
    description       TEXT,
    host_id           BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    cafe_id           BIGINT       NOT NULL REFERENCES cafes (id) ON DELETE CASCADE,
    scheduled_at      TIMESTAMPTZ  NOT NULL,
    max_participants  INTEGER      NOT NULL DEFAULT 4
                      CHECK (max_participants BETWEEN 2 AND 20),
    status            VARCHAR(20)  NOT NULL DEFAULT 'OPEN'
                      CHECK (status IN ('OPEN', 'FULL', 'CANCELLED', 'COMPLETED')),
    gender_preference VARCHAR(20)  NOT NULL DEFAULT 'ANY'
                      CHECK (gender_preference IN ('ANY', 'PRIA', 'WANITA')),
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_plans_host ON hangout_plans (host_id);
CREATE INDEX idx_plans_cafe ON hangout_plans (cafe_id);
CREATE INDEX idx_plans_status ON hangout_plans (status);
CREATE INDEX idx_plans_scheduled ON hangout_plans (scheduled_at);
CREATE TRIGGER trg_plans_updated_at
    BEFORE UPDATE ON hangout_plans
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ---------------------------------------------------------------------
-- 5. PLAN_PARTICIPANTS (relasi many-to-many user <-> plan + status join)
-- ---------------------------------------------------------------------
CREATE TABLE plan_participants (
    id        BIGSERIAL PRIMARY KEY,
    plan_id   BIGINT      NOT NULL REFERENCES hangout_plans (id) ON DELETE CASCADE,
    user_id   BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    status    VARCHAR(20) NOT NULL DEFAULT 'PENDING'
              CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'LEFT')),
    note      VARCHAR(255),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (plan_id, user_id)
);

CREATE INDEX idx_participants_plan ON plan_participants (plan_id);
CREATE INDEX idx_participants_user ON plan_participants (user_id);

-- ---------------------------------------------------------------------
-- 6. REVIEWS (ulasan kafe; satu pengguna satu ulasan per kafe)
-- ---------------------------------------------------------------------
CREATE TABLE reviews (
    id         BIGSERIAL PRIMARY KEY,
    cafe_id    BIGINT      NOT NULL REFERENCES cafes (id) ON DELETE CASCADE,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    plan_id    BIGINT REFERENCES hangout_plans (id) ON DELETE SET NULL,
    rating     INTEGER     NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment    TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (cafe_id, user_id)
);

CREATE INDEX idx_reviews_cafe ON reviews (cafe_id);
CREATE INDEX idx_reviews_user ON reviews (user_id);
CREATE TRIGGER trg_reviews_updated_at
    BEFORE UPDATE ON reviews
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
