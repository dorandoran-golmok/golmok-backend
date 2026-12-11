package com.golmok.adapter.out.persistence;

import com.golmok.application.port.out.NoiseReadingRepositoryPort;
import com.golmok.domain.model.noise.NoiseReading;
import com.golmok.domain.model.noise.NoiseSource;
import com.golmok.domain.model.noise.SensingFormat;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
class NoiseReadingJdbcAdapter implements NoiseReadingRepositoryPort {

  private static final int BATCH_SIZE = 500;

  private static final String UPSERT =
      """
      INSERT INTO noise_reading (sensor_serial, measured_hour, noise_min, noise_max, noise_avg,
                                 data_no, source, provider_collected_at, sensing_format,
                                 collected_at)
      VALUES (:serial, :hour, :min, :max, :avg, :dataNo, :source, :providerCollectedAt,
              :format, now())
      ON CONFLICT (sensor_serial, measured_hour) DO UPDATE SET
          noise_min = EXCLUDED.noise_min,
          noise_max = EXCLUDED.noise_max,
          noise_avg = EXCLUDED.noise_avg,
          data_no = EXCLUDED.data_no,
          source = EXCLUDED.source,
          provider_collected_at = EXCLUDED.provider_collected_at,
          sensing_format = EXCLUDED.sensing_format,
          collected_at = EXCLUDED.collected_at
      WHERE (EXCLUDED.sensing_format = 'COLON' AND noise_reading.sensing_format = 'DASH')
         OR (EXCLUDED.sensing_format = noise_reading.sensing_format
             AND (EXCLUDED.data_no > noise_reading.data_no
                  OR (EXCLUDED.data_no = noise_reading.data_no
                      AND (noise_reading.provider_collected_at IS NULL
                           OR (EXCLUDED.provider_collected_at IS NOT NULL
                               AND EXCLUDED.provider_collected_at
                                   >= noise_reading.provider_collected_at)))))
      """;

  private static final String FIND =
      """
      SELECT sensor_serial, measured_hour, noise_min, noise_max, noise_avg, data_no, source,
             provider_collected_at, sensing_format
      FROM noise_reading
      WHERE sensor_serial IN (:serials) AND measured_hour >= :from AND measured_hour < :to
      ORDER BY measured_hour, sensor_serial
      """;

  private final NamedParameterJdbcTemplate jdbc;

  @Override
  @Transactional
  public int upsertAll(Collection<NoiseReading> readings) {
    List<SqlParameterSource> params = readings.stream().map(NoiseReadingJdbcAdapter::params).toList();
    int changed = 0;
    for (int from = 0; from < params.size(); from += BATCH_SIZE) {
      List<SqlParameterSource> chunk = params.subList(from, Math.min(from + BATCH_SIZE, params.size()));
      for (int count : jdbc.batchUpdate(UPSERT, chunk.toArray(SqlParameterSource[]::new))) {
        changed += Math.max(count, 0);
      }
    }
    return changed;
  }

  @Override
  public List<NoiseReading> findBySensors(
      Collection<String> serials, Instant from, Instant toExclusive) {
    if (serials.isEmpty()) {
      return List.of();
    }
    return new ArrayList<>(
        jdbc.query(
            FIND,
            Map.of("serials", serials, "from", utc(from), "to", utc(toExclusive)),
            NoiseReadingJdbcAdapter::map));
  }

  private static SqlParameterSource params(NoiseReading reading) {
    return new MapSqlParameterSource()
        .addValue("serial", reading.sensorSerial())
        .addValue("hour", utc(reading.measuredHour()), Types.TIMESTAMP_WITH_TIMEZONE)
        .addValue("min", reading.noiseMin(), Types.NUMERIC)
        .addValue("max", reading.noiseMax(), Types.NUMERIC)
        .addValue("avg", reading.noiseAvg(), Types.NUMERIC)
        .addValue("dataNo", reading.dataNo(), Types.SMALLINT)
        .addValue("source", reading.source().name())
        .addValue(
            "providerCollectedAt",
            reading.providerCollectedAt() == null ? null : utc(reading.providerCollectedAt()),
            Types.TIMESTAMP_WITH_TIMEZONE)
        .addValue("format", reading.format().name());
  }

  private static NoiseReading map(ResultSet rs, int rowNum) throws SQLException {
    return new NoiseReading(
        rs.getString("sensor_serial"),
        instant(rs.getTimestamp("measured_hour")),
        rs.getBigDecimal("noise_min"),
        rs.getBigDecimal("noise_max"),
        rs.getBigDecimal("noise_avg"),
        rs.getInt("data_no"),
        NoiseSource.valueOf(rs.getString("source")),
        instant(rs.getTimestamp("provider_collected_at")),
        SensingFormat.valueOf(rs.getString("sensing_format")),
        null);
  }

  private static OffsetDateTime utc(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }

  private static Instant instant(Timestamp timestamp) {
    return timestamp == null ? null : timestamp.toInstant();
  }
}
