package com.golmok.adapter.in.web;

import com.golmok.adapter.in.web.idempotency.IdempotencyException;
import com.golmok.domain.exception.CouncilCodeTakenException;
import com.golmok.domain.exception.DomainException;
import com.golmok.domain.exception.InsufficientFundException;
import com.golmok.domain.exception.InvalidApprovalTransitionException;
import com.golmok.domain.exception.InvalidReversalException;
import com.golmok.domain.exception.NotCouncilMemberException;
import com.golmok.domain.exception.ResourceNotFoundException;
import com.golmok.domain.exception.SelfApprovalNotAllowedException;
import com.golmok.domain.exception.UnauthenticatedException;
import jakarta.validation.ConstraintViolationException;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(DomainException.class)
  public ProblemDetail handleDomain(DomainException e) {
    return problem(statusOf(e), e.getCode(), e.getMessage());
  }

  @ExceptionHandler(IdempotencyException.class)
  public ProblemDetail handleIdempotency(IdempotencyException e) {
    return problem(e.getStatus(), e.getCode(), e.getMessage());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ProblemDetail handleInvalidBody(MethodArgumentNotValidException e) {
    String detail =
        e.getBindingResult().getFieldErrors().stream()
            .map(error -> error.getField() + ": " + error.getDefaultMessage())
            .collect(Collectors.joining(", "));
    return problem(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", detail);
  }

  @ExceptionHandler({
    HandlerMethodValidationException.class,
    ConstraintViolationException.class,
    MethodArgumentTypeMismatchException.class
  })
  public ProblemDetail handleInvalidParameter(Exception e) {
    return problem(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "요청 파라미터가 올바르지 않습니다.");
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ProblemDetail handleUnreadable(HttpMessageNotReadableException e) {
    return problem(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "요청 본문을 읽을 수 없습니다.");
  }

  private HttpStatus statusOf(DomainException e) {
    if (e instanceof ResourceNotFoundException) {
      return HttpStatus.NOT_FOUND;
    }
    if (e instanceof UnauthenticatedException) {
      return HttpStatus.UNAUTHORIZED;
    }
    if (e instanceof SelfApprovalNotAllowedException || e instanceof NotCouncilMemberException) {
      return HttpStatus.FORBIDDEN;
    }
    if (e instanceof InvalidApprovalTransitionException
        || e instanceof InvalidReversalException
        || e instanceof InsufficientFundException
        || e instanceof CouncilCodeTakenException) {
      return HttpStatus.CONFLICT;
    }
    return HttpStatus.BAD_REQUEST;
  }

  private ProblemDetail problem(HttpStatus status, String code, String detail) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setProperty("code", code);
    return problem;
  }
}
