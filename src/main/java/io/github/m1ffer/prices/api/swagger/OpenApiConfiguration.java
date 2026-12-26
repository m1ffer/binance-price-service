package io.github.m1ffer.prices.api.swagger;

import io.github.m1ffer.prices.api.validation.ApiConstraints;
import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.service.dto.SimpleTrend;
import io.github.m1ffer.prices.service.trend.FirstLastAlgorithm;
import io.github.m1ffer.prices.service.trend.LinearRegressionAlgorithm;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.ComposedSchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import jakarta.validation.constraints.AssertTrue;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.customizers.ParameterCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;

@Configuration
public class OpenApiConfiguration {
    private static final String PROBLEM_JSON = org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE;
    private static final String SCHEMA_REF_PREFIX = "#/components/schemas/";
    private static final String PROBLEM_DETAIL_SCHEMA = "ProblemDetail";
    private static final String VALIDATION_PROBLEM_DETAIL_SCHEMA = "ValidationProblemDetail";
    private static final String PRICE_TREND_DETAILS_SCHEMA = "PriceTrendDetails";
    private static final String FIRST_LAST_DETAILS_SCHEMA = "FirstLastTrendDetails";
    private static final String LINEAR_REGRESSION_DETAILS_SCHEMA = "LinearRegressionTrendDetails";

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Binance Price Service API")
                        .version("1.0.0")
                        .description("REST API for retrieving tracked cryptocurrency symbols, latest prices, "
                                + "paginated history, range statistics, and trend calculations."));
    }

    @Bean
    public ParameterCustomizer hideValidationHelperParameters() {
        return (parameterModel, methodParameter) -> {
            if (methodParameter.hasParameterAnnotation(AssertTrue.class)
                    || methodParameter.hasMethodAnnotation(AssertTrue.class)) {
                return null;
            }
            return parameterModel;
        };
    }

    @Bean
    public OperationCustomizer customizeOperations() {
        return (operation, handlerMethod) -> {
            List<Parameter> parameters = operation.getParameters();
            boolean hasParameters = parameters != null && !parameters.isEmpty();
            if (hasParameters) {
                for (Parameter param : parameters) {
                    customizeParameter(param);
                }
            }

            ApiResponses responses = operation.getResponses();
            if (responses == null) {
                responses = new ApiResponses();
                operation.setResponses(responses);
            }
            if (hasParameters) {
                responses.addApiResponse("400", createBadRequestResponse());
            }
            responses.addApiResponse("500", createInternalErrorResponse());

            return operation;
        };
    }

    @Bean
    public OpenApiCustomizer customizeSchemas() {
        return openApi -> {
            Components components = openApi.getComponents();
            if (components == null) {
                components = new Components();
                openApi.setComponents(components);
            }

            registerSchema(components, SimpleTrend.class);
            registerSchema(components, FirstLastAlgorithm.FirstLastTrendDetails.class);
            registerSchema(components, LinearRegressionAlgorithm.LinearRegressionTrendDetails.class);

            Schema<?> trendDetailsSchema = new ComposedSchema()
                    .description("Algorithm-specific trend calculation details.")
                    .oneOf(List.of(
                            new Schema<>().$ref(SCHEMA_REF_PREFIX + FIRST_LAST_DETAILS_SCHEMA),
                            new Schema<>().$ref(SCHEMA_REF_PREFIX + LINEAR_REGRESSION_DETAILS_SCHEMA)
                    ));
            components.addSchemas(PRICE_TREND_DETAILS_SCHEMA, trendDetailsSchema);

            components.addSchemas(PROBLEM_DETAIL_SCHEMA, createProblemDetailSchema());
            components.addSchemas(VALIDATION_PROBLEM_DETAIL_SCHEMA, createValidationProblemDetailSchema());

            Map<String, Schema> schemas = components.getSchemas();
            if (schemas != null) {
                schemas.remove("SymbolRequest");
            }
        };
    }

    private void customizeParameter(Parameter param) {
        String name = param.getName();
        if (name == null) {
            return;
        }
        switch (name) {
            case "symbol" -> param
                    .description("Trading symbol name (case-insensitive, trimmed, max %d characters)."
                            .formatted(Symbol.SYMBOL_MAX_LENGTH))
                    .example("BTCUSDT");
            case "symbols" -> {
                Schema<?> arraySchema = new ArraySchema()
                        .maxItems(ApiConstraints.MAX_SYMBOLS_COUNT)
                        .items(new StringSchema()
                                .maxLength(Symbol.SYMBOL_MAX_LENGTH)
                                .example("BTCUSDT"));
                param.description("List of trading symbol names (case-insensitive, max %d items). "
                                .formatted(ApiConstraints.MAX_SYMBOLS_COUNT)
                                + "When omitted, returns latest prices for all tracked symbols.")
                        .schema(arraySchema);
            }
            case "from" -> param
                    .description("Inclusive start timestamp in ISO-8601 UTC format (between %s and %s)."
                            .formatted(
                                    ApiConstraints.MIN_SUPPORTED_DATE_STRING,
                                    ApiConstraints.MAX_SUPPORTED_DATE_STRING
                            ))
                    .example("2026-11-01T00:00:00Z");
            case "to" -> param
                    .description("Inclusive end timestamp in ISO-8601 UTC format (between %s and %s)."
                            .formatted(
                                    ApiConstraints.MIN_SUPPORTED_DATE_STRING,
                                    ApiConstraints.MAX_SUPPORTED_DATE_STRING
                            ))
                    .example("2026-11-02T00:00:00Z");
            case "cursor" -> param
                    .description("Pagination cursor timestamp in ISO-8601 UTC format from previous nextCursor. "
                            + "Must be within [from, to] when bounds are provided.")
                    .example("2026-11-01T12:00:00Z");
            case "size" -> param
                    .description("Maximum number of items per page (1..%d, default %s)."
                            .formatted(ApiConstraints.MAX_PAGE_SIZE, ApiConstraints.DEFAULT_PAGE_SIZE))
                    .example(Integer.parseInt(ApiConstraints.DEFAULT_PAGE_SIZE));
            case "direction" -> param
                    .description("Sort order by fetchedAt (case-insensitive, default %s)."
                            .formatted(ApiConstraints.DEFAULT_SORT_DIRECTION))
                    .example(ApiConstraints.DEFAULT_SORT_DIRECTION);
            case "algorithm" -> param
                    .description("Trend calculation algorithm name (case-insensitive, max %d characters). "
                            .formatted(ApiConstraints.ALGORITHM_NAME_MAX_LENGTH)
                            + "Available: %s, %s. Defaults to configured default algorithm when omitted."
                            .formatted(FirstLastAlgorithm.NAME, LinearRegressionAlgorithm.NAME))
                    .example(FirstLastAlgorithm.NAME);
            default -> {
                // Leave other parameters untouched
            }
        }
    }

    private void registerSchema(Components components, Class<?> type) {
        Map<String, Schema> readSchemas = ModelConverters.getInstance().readAll(type);
        readSchemas.forEach(components::addSchemas);
    }

    private ApiResponse createBadRequestResponse() {
        Schema<?> schema = new ComposedSchema()
                .oneOf(List.of(
                        new Schema<>().$ref(SCHEMA_REF_PREFIX + VALIDATION_PROBLEM_DETAIL_SCHEMA),
                        new Schema<>().$ref(SCHEMA_REF_PREFIX + PROBLEM_DETAIL_SCHEMA)
                ));
        return new ApiResponse()
                .description("Invalid request parameters, unknown symbol, or unknown algorithm")
                .content(new Content().addMediaType(PROBLEM_JSON, new MediaType().schema(schema)));
    }

    private ApiResponse createInternalErrorResponse() {
        Schema<?> schema = new Schema<>().$ref(SCHEMA_REF_PREFIX + PROBLEM_DETAIL_SCHEMA);
        return new ApiResponse()
                .description("Unexpected internal server error")
                .content(new Content().addMediaType(PROBLEM_JSON, new MediaType().schema(schema)));
    }

    private Schema<?> createProblemDetailSchema() {
        return new ObjectSchema()
                .description("RFC 9457 Problem Details error response.")
                .addProperty("type", new StringSchema().format("uri").example("about:blank"))
                .addProperty("title", new StringSchema().example("Bad Request"))
                .addProperty("status", new IntegerSchema().format("int32").example(400))
                .addProperty("detail", new StringSchema().example("Unknown symbol: DOGEUSDT"))
                .addProperty("instance", new StringSchema().format("uri").example("/api/v1/prices/latest"));
    }

    private Schema<?> createValidationProblemDetailSchema() {
        Schema<?> errorsExtension = new ObjectSchema()
                .addProperty("errors", new ArraySchema()
                        .description("List of validation error messages.")
                        .items(new StringSchema().example("Parameter 'symbol' must not be blank")));
        return new ComposedSchema()
                .description("RFC 9457 Problem Details response returned when request validation fails.")
                .allOf(List.of(
                        new Schema<>().$ref(SCHEMA_REF_PREFIX + PROBLEM_DETAIL_SCHEMA),
                        errorsExtension
                ));
    }
}
