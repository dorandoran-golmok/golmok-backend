package com.golmok.adapter.out.external;

import com.golmok.application.port.out.SdotCsvReaderPort;
import com.golmok.domain.model.noise.NoiseReading;
import com.golmok.domain.model.noise.NoiseSource;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

@Component
public class SdotWeeklyCsvReader implements SdotCsvReaderPort {

  static final Charset CP949 = Charset.forName("MS949");
  static final int COLUMN_COUNT = 59;
  static final int SERIAL = 1;
  static final int SENSING_TIME = 2;
  static final int MAX_NOISE = 24;
  static final int AVG_NOISE = 25;
  static final int MIN_NOISE = 26;
  static final int COLLECTED_AT = 57;
  static final int DATA_NO = 58;

  static final Map<Integer, String> EXPECTED_HEADERS =
      Map.of(
          SERIAL, "시리얼",
          SENSING_TIME, "센서 시간",
          MAX_NOISE, "최대 소음",
          AVG_NOISE, "평균 소음",
          MIN_NOISE, "최소 소음",
          COLLECTED_AT, "데이터수집시간",
          DATA_NO, "데이터구분번호");

  @Override
  public CsvReadStats read(
      Path file, Set<String> serials, int batchSize, Consumer<List<NoiseReading>> sink) {
    long total = 0;
    long matched = 0;
    long invalid = 0;
    List<NoiseReading> batch = new ArrayList<>(batchSize);
    try (BufferedReader reader = Files.newBufferedReader(file, CP949)) {
      verifyHeader(reader.readLine());
      String line;
      while ((line = reader.readLine()) != null) {
        if (line.isEmpty()) {
          continue;
        }
        total++;
        String[] fields = line.split(",", -1);
        if (fields.length != COLUMN_COUNT) {
          invalid++;
          continue;
        }
        String serial = fields[SERIAL].trim();
        if (!serials.contains(serial)) {
          continue;
        }
        matched++;
        try {
          batch.add(
              SdotValues.reading(
                  serial,
                  fields[SENSING_TIME],
                  fields[MAX_NOISE],
                  fields[AVG_NOISE],
                  fields[MIN_NOISE],
                  fields[COLLECTED_AT],
                  fields[DATA_NO],
                  NoiseSource.CSV));
        } catch (RuntimeException e) {
          invalid++;
          continue;
        }
        if (batch.size() >= batchSize) {
          sink.accept(List.copyOf(batch));
          batch.clear();
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException("CSV 파일을 읽을 수 없습니다.", e);
    }
    if (!batch.isEmpty()) {
      sink.accept(List.copyOf(batch));
    }
    return new CsvReadStats(total, matched, invalid);
  }

  static void verifyHeader(String headerLine) {
    if (headerLine == null) {
      throw new IllegalStateException("CSV 헤더가 없습니다.");
    }
    String header = headerLine.startsWith("﻿") ? headerLine.substring(1) : headerLine;
    String[] columns = header.split(",", -1);
    if (columns.length != COLUMN_COUNT) {
      throw new IllegalStateException(
          "CSV 컬럼 수가 " + COLUMN_COUNT + "개가 아닙니다: " + columns.length);
    }
    EXPECTED_HEADERS.forEach(
        (index, expected) -> {
          if (!expected.equals(columns[index].trim())) {
            throw new IllegalStateException(
                "CSV 헤더 " + index + "번이 '" + expected + "'가 아닙니다: '" + columns[index].trim() + "'");
          }
        });
  }
}
