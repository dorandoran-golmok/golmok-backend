package com.golmok.support;

import org.springframework.jdbc.core.JdbcTemplate;

public final class NoiseTestData {

  private NoiseTestData() {}

  public static void reset(JdbcTemplate ownerJdbc) {
    ownerJdbc.execute("TRUNCATE noise_reading, noise_daily_grade RESTART IDENTITY");
  }

  public static void useOnlySensors(JdbcTemplate ownerJdbc, long alleyId, String... serials) {
    ownerJdbc.update("DELETE FROM alley_sensor");
    for (String serial : serials) {
      registerSensor(ownerJdbc, alleyId, serial);
    }
  }

  public static void registerSensor(JdbcTemplate ownerJdbc, long alleyId, String serial) {
    ownerJdbc.update(
        "INSERT INTO sdot_sensor (serial, location_name) VALUES (?, ?) ON CONFLICT DO NOTHING",
        serial,
        "테스트 센서 " + serial);
    ownerJdbc.update(
        "INSERT INTO alley_sensor (alley_id, sensor_serial) VALUES (?, ?) ON CONFLICT DO NOTHING",
        alleyId,
        serial);
  }
}
