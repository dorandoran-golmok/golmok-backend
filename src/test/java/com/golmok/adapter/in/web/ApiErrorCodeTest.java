package com.golmok.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.domain.exception.DomainException;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.http.HttpStatus;

class ApiErrorCodeTest {

  @Test
  @DisplayName("모든 도메인 예외 코드가 API 오류 코드 목록에 있다")
  void everyDomainCodeIsDocumented() throws Exception {
    ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
    scanner.addIncludeFilter(new AssignableTypeFilter(DomainException.class));
    Set<String> documented = Arrays.stream(ApiErrorCode.values()).map(Enum::name).collect(Collectors.toSet());
    Set<BeanDefinition> candidates = scanner.findCandidateComponents("com.golmok.domain.exception");
    assertThat(candidates).hasSizeGreaterThan(10);
    for (BeanDefinition candidate : candidates) {
      Class<?> type = Class.forName(candidate.getBeanClassName());
      DomainException exception = (DomainException) type.getConstructor(String.class).newInstance("x");
      assertThat(documented).as(type.getSimpleName()).contains(exception.getCode());
    }
  }

  @Test
  @DisplayName("코드별 HTTP 상태")
  void statuses() {
    assertThat(ApiErrorCode.statusOf("RESOURCE_NOT_FOUND")).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(ApiErrorCode.statusOf("SELF_APPROVAL_NOT_ALLOWED")).isEqualTo(HttpStatus.FORBIDDEN);
    assertThat(ApiErrorCode.statusOf("NOT_COUNCIL_MEMBER")).isEqualTo(HttpStatus.FORBIDDEN);
    assertThat(ApiErrorCode.statusOf("UNAUTHENTICATED")).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(ApiErrorCode.statusOf("INSUFFICIENT_FUND")).isEqualTo(HttpStatus.CONFLICT);
    assertThat(ApiErrorCode.statusOf("COUNCIL_CODE_TAKEN")).isEqualTo(HttpStatus.CONFLICT);
    assertThat(ApiErrorCode.statusOf("INVALID_MONEY")).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(ApiErrorCode.statusOf("UNKNOWN")).isEqualTo(HttpStatus.BAD_REQUEST);
  }
}
