package com.golmok.adapter.in.cli;

import com.golmok.application.port.in.ImportNoiseCsvUseCase;
import com.golmok.application.port.in.ImportNoiseCsvUseCase.GradeOptions;
import com.golmok.application.port.in.ImportNoiseCsvUseCase.ImportReport;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Profile("import")
public class NoiseCsvImportRunner implements ApplicationRunner, ExitCodeGenerator {

  private final ImportNoiseCsvUseCase importNoiseCsvUseCase;
  private final List<String> files;
  private final boolean grade;
  private final String gradeFrom;
  private final String gradeTo;
  private ImportReport report;
  private int exitCode;

  public NoiseCsvImportRunner(
      ImportNoiseCsvUseCase importNoiseCsvUseCase,
      @Value("${golmok.import.files:}") List<String> files,
      @Value("${golmok.import.grade:true}") boolean grade,
      @Value("${golmok.import.grade-from:}") String gradeFrom,
      @Value("${golmok.import.grade-to:}") String gradeTo) {
    this.importNoiseCsvUseCase = importNoiseCsvUseCase;
    this.files = files;
    this.grade = grade;
    this.gradeFrom = gradeFrom;
    this.gradeTo = gradeTo;
  }

  @Override
  public void run(ApplicationArguments args) {
    List<Path> paths = new ArrayList<>();
    files.stream().filter(file -> !file.isBlank()).forEach(file -> paths.add(Path.of(file.trim())));
    args.getNonOptionArgs().forEach(file -> paths.add(Path.of(file)));
    if (paths.isEmpty()) {
      log.error("가져올 CSV 파일이 없습니다. golmok.import.files 또는 인자로 경로를 넘기세요.");
      exitCode = 2;
      return;
    }
    for (Path path : paths) {
      if (!Files.isRegularFile(path)) {
        log.error("CSV 파일을 찾을 수 없습니다: {}", path.getFileName());
        exitCode = 2;
        return;
      }
    }
    GradeOptions options;
    try {
      options = new GradeOptions(grade, date(gradeFrom), date(gradeTo));
    } catch (RuntimeException e) {
      log.error("등급 범위 설정 오류: {}", e.getMessage());
      exitCode = 2;
      return;
    }
    try {
      report = importNoiseCsvUseCase.importFiles(paths, options);
    } catch (RuntimeException e) {
      log.error("CSV 백필 실패 error={}", e.getMessage());
      exitCode = 1;
      return;
    }
    log(report);
  }

  private static LocalDate date(String value) {
    return value == null || value.isBlank() ? null : LocalDate.parse(value.trim());
  }

  private static void log(ImportReport report) {
    report
        .files()
        .forEach(
            file ->
                log.info(
                    "CSV file={} 전체행={} 대상행={} 오류행={} 온전한시간={}~{}",
                    file.fileName(),
                    file.totalRows(),
                    file.matchedRows(),
                    file.invalidRows(),
                    file.firstFullHour(),
                    file.lastFullHour()));
    log.info(
        "채택행={} 저장={} 버린행={}", report.selectedRows(), report.savedRows(), report.droppedRows());
    report
        .sensors()
        .forEach(
            (serial, coverage) ->
                log.info(
                    "  센서 {} 행={} 값있는시간={} 기대시간={} 결측시간={}",
                    serial,
                    coverage.rows(),
                    coverage.hoursWithValue(),
                    coverage.expectedHours(),
                    coverage.missingHours()));
    log.info("등급 계산 날짜 {}", report.gradedDates());
    report.skippedDates().forEach((date, reason) -> log.info("  등급 건너뜀 date={} reason={}", date, reason));
    report
        .newGrades()
        .forEach(
            grade ->
                log.info(
                    "  등급 alley={} date={} grade={} quality={} avg={} cells={}/{} dash={}",
                    grade.alleyId(),
                    grade.gradeDate(),
                    grade.grade(),
                    grade.quality(),
                    grade.windowAvg(),
                    grade.filledCells(),
                    grade.expectedCells(),
                    grade.dashCells()));
    report
        .alleys()
        .forEach(
            (alleyId, stats) ->
                log.info(
                    "저녁 에너지 평균 alley={} 평가일={} 데이터없음={} 최소={} 25%={} 중앙={} 75%={} 최대={} 등급일수={} 품질일수={}",
                    alleyId,
                    stats.evaluatedDays(),
                    stats.daysWithoutData(),
                    stats.min(),
                    stats.p25(),
                    stats.median(),
                    stats.p75(),
                    stats.max(),
                    stats.gradeDays(),
                    stats.qualityDays()));
  }

  public ImportReport report() {
    return report;
  }

  @Override
  public int getExitCode() {
    return exitCode;
  }
}
