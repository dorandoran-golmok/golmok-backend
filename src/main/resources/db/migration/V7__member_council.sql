CREATE TABLE member (
    id            BIGSERIAL    PRIMARY KEY,
    kakao_id      VARCHAR(64)  UNIQUE,
    role          VARCHAR(10)  NOT NULL DEFAULT 'GUEST',
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_login_at TIMESTAMPTZ,
    CONSTRAINT ck_member_role CHECK (role IN ('GUEST', 'RESIDENT', 'COUNCIL')),
    CONSTRAINT ck_member_kakao_id CHECK (kakao_id IS NULL OR length(btrim(kakao_id)) > 0)
);

CREATE TABLE council_member (
    id           BIGSERIAL    PRIMARY KEY,
    member_id    BIGINT       UNIQUE REFERENCES member (id),
    public_code  VARCHAR(40)  NOT NULL UNIQUE,
    display_name VARCHAR(40)  NOT NULL,
    active       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_council_member_code CHECK (public_code ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_council_member_name CHECK (length(btrim(display_name)) > 0),
    CONSTRAINT ck_council_member_active_linked CHECK (NOT active OR member_id IS NOT NULL)
);

CREATE TABLE temporary_login (
    username  VARCHAR(40) PRIMARY KEY,
    member_id BIGINT      NOT NULL UNIQUE REFERENCES member (id)
);
