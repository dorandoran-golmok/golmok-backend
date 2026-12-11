package com.golmok.adapter.out.persistence;

import com.golmok.application.port.out.NoiseGradeRepositoryPort;
import com.golmok.domain.model.noise.NoiseDailyGrade;
import com.golmok.domain.model.noise.NoiseQuality;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class NoiseGradeJdbcAdapter implements NoiseGradeRepositoryPort {

  private static final String COLUMNS =
      "alley_id, grade_date, grade, quality, window_avg, window_max, sensor_count, hour_count, "
          + "filled_cells, expected_cells, dash_cells, criteria, decided_at";

  private static final String INSERT =
      "INSERT INTO noise_daily_grade ("
          + COLUMNS
          + ") VALUES (:alleyId, :gradeDate, :grade, :quality, :windowAvg, :windowMax, "
          + ":sensorCount, :hourCount, :filledCells, :expectedCells, :dashCells, :criteria, :decidedAt) "
          + "ON CONFLICT (alley_id, grade_date) DO NOTHING";

  private final NamedParameterJdbcTemplate jdbc;

  @Override
  public boolean insertIfAbsent(NoiseDailyGrade grade) {
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("alleyId", grade.alleyId())
            .addValue("gradeDate", grade.gradeDate(), Types.DATE)
            .addValue("grade", grade.grade(), Types.SMALLINT)
            .addValue("quality", grade.quality().name())
            .addValue("windowAvg", grade.windowAvg(), Types.NUMERIC)
            .addValue("windowMax", grade.windowMax(), Types.NUMERIC)
            .addValue("sensorCount", grade.sensorCount())
            .addValue("hourCount", grade.hourCount())
            .addValue("filledCells", grade.filledCells())
            .addValue("expectedCells", grade.expectedCells())
            .addValue("dashCells", grade.dashCells(), Types.INTEGER)
            .addValue("criteria", grade.criteria())
            .addValue(
                "decidedAt", grade.decidedAt().atOffset(ZoneOffset.UTC), Types.TIMESTAMP_WITH_TIMEZONE);
    return jdbc.update(INSERT, params) == 1;
  }

  @Override
  public Optional<NoiseDailyGrade> find(long alleyId, LocalDate gradeDate) {
    return jdbc
        .query(
            "SELECT " + COLUMNS + " FROM noise_daily_grade WHERE alley_id = :alleyId AND grade_date = :date",
            Map.of("alleyId", alleyId, "date", gradeDate),
            NoiseGradeJdbcAdapter::map)
        .stream()
        .findFirst();
  }

  @Override
  public List<NoiseDailyGrade> findByAlley(long alleyId, LocalDate from, LocalDate to) {
    return jdbc.query(
        "SELECT "
            + COLUMNS
            + " FROM noise_daily_grade WHERE alley_id = :alleyId "
            + "AND grade_date BETWEEN :from AND :to ORDER BY grade_date",
        Map.of("alleyId", alleyId, "from", from, "to", to),
        NoiseGradeJdbcAdapter::map);
  }

  private static NoiseDailyGrade map(ResultSet rs, int rowNum) throws SQLException {
    Object grade = rs.getObject("grade");
    return new NoiseDailyGrade(
        rs.getLong("alley_id"),
        rs.getDate("grade_date").toLocalDate(),
        grade == null ? null : ((Number) grade).intValue(),
        NoiseQuality.valueOf(rs.getString("quality")),
        rs.getBigDecimal("window_avg"),
        rs.getBigDecimal("window_max"),
        rs.getInt("sensor_count"),
        rs.getInt("hour_count"),
        rs.getInt("filled_cells"),
        rs.getInt("expected_cells"),
        (Integer) rs.getObject("dash_cells", Integer.class),
        rs.getString("criteria"),
        rs.getTimestamp("decided_at").toInstant());
  }
}
