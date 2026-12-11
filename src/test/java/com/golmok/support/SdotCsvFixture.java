package com.golmok.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public final class SdotCsvFixture {

  public static final Path SAMPLE = Path.of("src/test/resources/sdot/sample_week.csv");
  private static final Charset CP949 = Charset.forName("MS949");
  private static final DateTimeFormatter COLON = DateTimeFormatter.ofPattern("yyyy-MM-dd'_'HH:mm:ss");
  private static final DateTimeFormatter DASH = DateTimeFormatter.ofPattern("yyyy-MM-dd'_'HH-mm-ss");
  private static final DateTimeFormatter COLLECTED = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

  private final String header;
  private final String[] template;
  private final List<String> lines = new ArrayList<>();

  private SdotCsvFixture() {
    try {
      List<String> sample = Files.readAllLines(SAMPLE, CP949);
      header = sample.get(0);
      template =
          sample.stream()
              .filter(line -> line.contains(",OC3CL200048,"))
              .findFirst()
              .orElseThrow()
              .split(",", -1);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  public static SdotCsvFixture create() {
    return new SdotCsvFixture();
  }

  public SdotCsvFixture colon(String serial, LocalDateTime hour, String avg) {
    LocalDateTime measured = hour.withMinute(7);
    return row(serial, COLON.format(measured), avg, measured.plusSeconds(20));
  }

  public SdotCsvFixture dash(String serial, LocalDateTime hour, String avg, LocalDateTime collected) {
    return row(serial, DASH.format(hour), avg, collected);
  }

  public SdotCsvFixture hours(List<String> serials, LocalDateTime from, LocalDateTime toExclusive, String avg) {
    for (LocalDateTime hour = from; hour.isBefore(toExclusive); hour = hour.plusHours(1)) {
      for (String serial : serials) {
        colon(serial, hour, avg);
      }
    }
    return this;
  }

  private SdotCsvFixture row(String serial, String sensing, String avg, LocalDateTime collected) {
    String[] fields = template.clone();
    fields[1] = serial;
    fields[2] = sensing;
    fields[24] = avg;
    fields[25] = avg;
    fields[26] = avg;
    fields[57] = COLLECTED.format(collected);
    fields[58] = "1";
    lines.add(String.join(",", fields));
    return this;
  }

  public Path write(Path dir, String name) {
    try {
      Path file = dir.resolve(name);
      StringBuilder content = new StringBuilder(header.replace("\r", "")).append("\r\n");
      lines.forEach(line -> content.append(line).append('\n'));
      Files.write(file, content.toString().getBytes(CP949));
      return file;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
