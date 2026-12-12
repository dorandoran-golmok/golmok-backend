package com.golmok.adapter.in.web.openapi;

import com.golmok.adapter.in.web.ApiErrorCode;
import com.golmok.adapter.in.web.idempotency.IdempotencyAspect;
import com.golmok.adapter.in.web.idempotency.Idempotent;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.method.HandlerMethod;

@Component
public class ProblemResponsesCustomizer implements OperationCustomizer, GlobalOpenApiCustomizer {

  public static final String PROBLEM_SCHEMA = "Problem";
  private static final String PROBLEM_JSON = "application/problem+json";
  private static final Set<String> AUTHENTICATED_PREFIXES = Set.of("/api/admin", "/api/me");

  @Override
  public Operation customize(Operation operation, HandlerMethod handlerMethod) {
    Set<ApiErrorCode> codes = EnumSet.noneOf(ApiErrorCode.class);
    ApiErrors declared = handlerMethod.getMethodAnnotation(ApiErrors.class);
    if (declared != null) {
      codes.addAll(List.of(declared.value()));
    }
    if (handlerMethod.getMethodParameters().length > 0) {
      codes.add(ApiErrorCode.INVALID_REQUEST);
    }
    if (requiresLogin(handlerMethod)) {
      codes.add(ApiErrorCode.UNAUTHENTICATED);
      codes.add(ApiErrorCode.FORBIDDEN);
    }
    if (handlerMethod.hasMethodAnnotation(Idempotent.class)) {
      codes.add(ApiErrorCode.IDEMPOTENCY_KEY_REQUIRED);
      codes.add(ApiErrorCode.IDEMPOTENCY_IN_PROGRESS);
      codes.add(ApiErrorCode.IDEMPOTENCY_KEY_REUSED);
      operation.addParametersItem(
          new HeaderParameter()
              .name(IdempotencyAspect.HEADER)
              .required(true)
              .description("같은 요청을 다시 보낼 때 쓰는 키. 영문, 숫자, '-', '_', ':', '.'로 1~100자")
              .schema(new StringSchema().pattern("^[A-Za-z0-9_\\-:.]{1,100}$").maxLength(100)));
    }
    Map<Integer, List<ApiErrorCode>> byStatus = new TreeMap<>();
    codes.forEach(code -> byStatus.computeIfAbsent(code.status().value(), status -> new ArrayList<>()).add(code));
    ApiResponses responses = operation.getResponses() == null ? new ApiResponses() : operation.getResponses();
    byStatus.forEach(
        (status, statusCodes) ->
            responses.addApiResponse(
                String.valueOf(status),
                new ApiResponse()
                    .description(
                        statusCodes.get(0).status().getReasonPhrase()
                            + ": "
                            + String.join(", ", statusCodes.stream().map(Enum::name).toList()))
                    .content(
                        new Content()
                            .addMediaType(PROBLEM_JSON, new MediaType().schema(problemWith(statusCodes))))));
    operation.setResponses(responses);
    return operation;
  }

  @Override
  public void customise(OpenAPI openApi) {
    openApi.getComponents().addSchemas(PROBLEM_SCHEMA, problemSchema());
  }

  private static boolean requiresLogin(HandlerMethod handlerMethod) {
    RequestMapping mapping =
        AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getBeanType(), RequestMapping.class);
    if (mapping == null) {
      return false;
    }
    for (String path : mapping.path()) {
      for (String prefix : AUTHENTICATED_PREFIXES) {
        if (path.startsWith(prefix)) {
          return true;
        }
      }
    }
    return false;
  }

  private static Schema<?> problemWith(List<ApiErrorCode> codes) {
    StringSchema code = new StringSchema();
    codes.forEach(value -> code.addEnumItem(value.name()));
    return new Schema<>()
        .allOf(
            List.of(
                new Schema<>().$ref("#/components/schemas/" + PROBLEM_SCHEMA),
                new ObjectSchema().addProperty("code", code)));
  }

  private static Schema<?> problemSchema() {
    return new ObjectSchema()
        .description("RFC 9457 문제 응답. code로 원인을 구분한다.")
        .addProperty("type", new StringSchema().example("about:blank"))
        .addProperty("title", new StringSchema())
        .addProperty("status", new IntegerSchema())
        .addProperty("detail", new StringSchema())
        .addProperty("instance", new StringSchema())
        .addProperty("code", new StringSchema())
        .required(List.of("title", "status", "code"));
  }
}
