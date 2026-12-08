package com.golmok.adapter.in.cli;

import com.golmok.application.port.in.ImportNoiseCsvUseCase;
import com.golmok.application.port.in.ImportNoiseCsvUseCase.ImportResult;
import java.nio.file.Files;
import java.nio.file.Path;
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
  private final List<ImportResult> results = new ArrayList<>();
  private int exitCode;

  public NoiseCsvImportRunner(
      ImportNoiseCsvUseCase importNoiseCsvUseCase,
      @Value("${golmok.import.files:}") List<String> files,
      @Value("${golmok.import.grade:true}") boolean grade) {
    this.importNoiseCsvUseCase = importNoiseCsvUseCase;
    this.files = files;
    this.grade = grade;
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
    for (Path path : paths) {
      try {
        ImportResult result = importNoiseCsvUseCase.importFile(path, grade);
        results.add(result);
        report(result);
      } catch (RuntimeException e) {
        log.error("CSV 백필 실패 file={} error={}", path.getFileName(), e.getMessage());
        exitCode = 1;
        return;
      }
    }
  }

  private void report(ImportResult result) {
    log.info(
        "CSV 백필 file={} 전체행={} 대상행={} 오류행={} 저장={} 기간={}~{}",
        result.fileName(),
        result.totalRows(),
        result.matchedRows(),
        result.invalidRows(),
        result.savedRows(),
        result.firstHour(),
        result.lastHour());
    result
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
    result
        .grades()
        .forEach(
            grade ->
                log.info(
                    "  등급 alley={} date={} grade={} quality={} avg={} cells={}/{}",
                    grade.alleyId(),
                    grade.gradeDate(),
                    grade.grade(),
                    grade.quality(),
                    grade.windowAvg(),
                    grade.filledCells(),
                    grade.expectedCells()));
  }

  public List<ImportResult> results() {
    return List.copyOf(results);
  }

  @Override
  public int getExitCode() {
    return exitCode;
  }
}
