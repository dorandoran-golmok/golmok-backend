package com.golmok.adapter.in.web.dto;

public final class NoiseNotice {

  public static final String MEASUREMENT = "S-DoT 간이측정기 기준, 법정 측정값 아님";
  public static final String ATTRIBUTION = "서울특별시 S-DoT 환경정보, 서울 열린데이터광장";
  public static final String UNIT = "dB";
  public static final String TIMEZONE = "Asia/Seoul";

  private NoiseNotice() {}

  public static String sensorLocation(int sensorCount, int radiusMeters) {
    return "센서 위치: 역 기준 반경 " + radiusMeters + "m 안 " + sensorCount + "대";
  }
}
