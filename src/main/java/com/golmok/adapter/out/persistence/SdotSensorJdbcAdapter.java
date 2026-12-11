package com.golmok.adapter.out.persistence;

import com.golmok.application.port.out.SdotSensorQueryPort;
import com.golmok.domain.model.noise.SdotSensor;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class SdotSensorJdbcAdapter implements SdotSensorQueryPort {

  private static final String SENSORS =
      """
      SELECT a.alley_id, s.serial, s.location_name, s.latitude, s.longitude, s.active, s.notice
      FROM alley_sensor a JOIN sdot_sensor s ON s.serial = a.sensor_serial
      WHERE s.active
      """;

  private final NamedParameterJdbcTemplate jdbc;

  @Override
  public Set<String> registeredSerials() {
    return new LinkedHashSet<>(
        jdbc.queryForList(
            "SELECT DISTINCT a.sensor_serial FROM alley_sensor a "
                + "JOIN sdot_sensor s ON s.serial = a.sensor_serial WHERE s.active "
                + "ORDER BY a.sensor_serial",
            Map.of(),
            String.class));
  }

  @Override
  public List<SdotSensor> sensorsOfAlley(long alleyId) {
    return jdbc.query(
        SENSORS + " AND a.alley_id = :alleyId ORDER BY s.serial",
        Map.of("alleyId", alleyId),
        SdotSensorJdbcAdapter::map);
  }

  @Override
  public Map<Long, List<SdotSensor>> sensorsByAlley() {
    Map<Long, List<SdotSensor>> result = new LinkedHashMap<>();
    jdbc.query(
        SENSORS + " ORDER BY a.alley_id, s.serial",
        Map.of(),
        (ResultSet rs) -> {
          result
              .computeIfAbsent(rs.getLong("alley_id"), id -> new ArrayList<>())
              .add(map(rs, 0));
        });
    return result;
  }

  private static SdotSensor map(ResultSet rs, int rowNum) throws SQLException {
    return new SdotSensor(
        rs.getString("serial"),
        rs.getString("location_name"),
        rs.getBigDecimal("latitude"),
        rs.getBigDecimal("longitude"),
        rs.getBoolean("active"),
        rs.getString("notice"));
  }
}
