ALTER TABLE noise_reading
    ADD COLUMN sensing_format VARCHAR(5) NOT NULL DEFAULT 'COLON',
    ADD CONSTRAINT ck_noise_reading_sensing_format CHECK (sensing_format IN ('COLON', 'DASH'));
