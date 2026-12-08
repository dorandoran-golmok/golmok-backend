CREATE TABLE sdot_sensor (
    serial        VARCHAR(20)   PRIMARY KEY,
    location_name VARCHAR(200)  NOT NULL,
    latitude      NUMERIC(10,7),
    longitude     NUMERIC(10,7),
    active        BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_sdot_sensor_serial CHECK (serial ~ '^[A-Z0-9]{6,20}$'),
    CONSTRAINT ck_sdot_sensor_latitude CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_sdot_sensor_longitude CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180)
);

CREATE TABLE alley_sensor (
    alley_id      BIGINT       NOT NULL REFERENCES alley (id),
    sensor_serial VARCHAR(20)  NOT NULL REFERENCES sdot_sensor (serial),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_alley_sensor PRIMARY KEY (alley_id, sensor_serial)
);

CREATE INDEX ix_alley_sensor_sensor ON alley_sensor (sensor_serial);

CREATE TABLE noise_reading (
    id                    BIGSERIAL     PRIMARY KEY,
    sensor_serial         VARCHAR(20)   NOT NULL REFERENCES sdot_sensor (serial),
    measured_hour         TIMESTAMPTZ   NOT NULL,
    noise_min             NUMERIC(6,2),
    noise_max             NUMERIC(6,2),
    noise_avg             NUMERIC(6,2),
    data_no               SMALLINT      NOT NULL,
    source                VARCHAR(10)   NOT NULL,
    provider_collected_at TIMESTAMPTZ,
    collected_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uk_noise_reading_sensor_hour UNIQUE (sensor_serial, measured_hour),
    CONSTRAINT ck_noise_reading_hour CHECK (extract(epoch FROM measured_hour) = floor(extract(epoch FROM measured_hour) / 3600) * 3600),
    CONSTRAINT ck_noise_reading_data_no CHECK (data_no IN (1, 2)),
    CONSTRAINT ck_noise_reading_source CHECK (source IN ('API', 'CSV', 'FAKE')),
    CONSTRAINT ck_noise_reading_min CHECK (noise_min IS NULL OR noise_min BETWEEN 0 AND 200),
    CONSTRAINT ck_noise_reading_max CHECK (noise_max IS NULL OR noise_max BETWEEN 0 AND 200),
    CONSTRAINT ck_noise_reading_avg CHECK (noise_avg IS NULL OR noise_avg BETWEEN 0 AND 200)
);

CREATE INDEX ix_noise_reading_hour ON noise_reading (measured_hour);

CREATE TABLE noise_daily_grade (
    id             BIGSERIAL     PRIMARY KEY,
    alley_id       BIGINT        NOT NULL REFERENCES alley (id),
    grade_date     DATE          NOT NULL,
    grade          SMALLINT,
    quality        VARCHAR(1)    NOT NULL,
    window_avg     NUMERIC(6,2),
    window_max     NUMERIC(6,2),
    sensor_count   INTEGER       NOT NULL,
    hour_count     INTEGER       NOT NULL,
    filled_cells   INTEGER       NOT NULL,
    expected_cells INTEGER       NOT NULL,
    criteria       VARCHAR(200)  NOT NULL,
    decided_at     TIMESTAMPTZ   NOT NULL,
    CONSTRAINT uk_noise_daily_grade_alley_date UNIQUE (alley_id, grade_date),
    CONSTRAINT ck_noise_daily_grade_grade CHECK (grade IS NULL OR grade BETWEEN 1 AND 5),
    CONSTRAINT ck_noise_daily_grade_quality CHECK (quality IN ('A', 'B', 'C')),
    CONSTRAINT ck_noise_daily_grade_graded CHECK ((grade IS NULL) = (window_avg IS NULL)),
    CONSTRAINT ck_noise_daily_grade_empty CHECK (grade IS NOT NULL OR (quality = 'C' AND filled_cells = 0)),
    CONSTRAINT ck_noise_daily_grade_cells CHECK (filled_cells BETWEEN 0 AND expected_cells),
    CONSTRAINT ck_noise_daily_grade_counts CHECK (sensor_count >= 0 AND hour_count >= 0)
);
