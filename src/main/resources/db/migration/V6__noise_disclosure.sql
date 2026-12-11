ALTER TABLE noise_daily_grade ADD COLUMN dash_cells INTEGER;
ALTER TABLE noise_daily_grade ADD CONSTRAINT ck_noise_daily_grade_dash_cells
    CHECK (dash_cells IS NULL OR dash_cells BETWEEN 0 AND filled_cells);

ALTER TABLE sdot_sensor ADD COLUMN notice VARCHAR(200);
ALTER TABLE sdot_sensor ADD CONSTRAINT ck_sdot_sensor_notice
    CHECK (notice IS NULL OR length(btrim(notice)) > 0);

UPDATE sdot_sensor
SET notice = '2026-12-03 데이터 형식 변경 이후 저녁 값이 46~47 dB로 거의 일정함. 센서 상태 확인 중.'
WHERE serial = 'V02Q1940390';
