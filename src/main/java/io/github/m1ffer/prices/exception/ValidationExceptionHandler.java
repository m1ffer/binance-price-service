package io.github.m1ffer.prices.exception;

import io.github.m1ffer.prices.controller.PriceController;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.Errors;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackageClasses = PriceController.class)
public class ValidationExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request
    ) {
        List<String> errors = ex.getAllErrors().stream()
                .map(error -> resolveValidationError(error, null, ex.getBindingResult()))
                .toList();

        return buildValidationResponse(errors, headers, status);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request
    ) {
        List<String> errors = ex.getParameterValidationResults().stream()
                .flatMap(this::extractParameterErrors)
                .toList();

        return buildValidationResponse(errors, headers, status);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request
    ) {
        String message = ex instanceof MethodArgumentTypeMismatchException mismatch
                ? formatTypeMismatchMessage(mismatch.getName(), mismatch.getRequiredType(), mismatch.getValue())
                : ex.getMessage();

        return buildValidationResponse(List.of(message), headers, status);
    }

    private Stream<String> extractParameterErrors(ParameterValidationResult result) {
        String paramName = result.getMethodParameter().getParameterName();
        Errors bindingErrors = result instanceof Errors e ? e : null;
        return result.getResolvableErrors().stream()
                .map(error -> resolveValidationError(error, paramName, bindingErrors));
    }

    private String resolveValidationError(
            MessageSourceResolvable error,
            String fallbackParamName,
            Errors bindingErrors
    ) {
        if (error instanceof FieldError fieldError && !"AssertTrue".equals(fieldError.getCode())) {
            if (fieldError.isBindingFailure()) {
                Class<?> fieldType = bindingErrors != null
                        ? bindingErrors.getFieldType(fieldError.getField())
                        : null;
                return formatTypeMismatchMessage(fieldError.getField(), fieldType, fieldError.getRejectedValue());
            }
            return formatErrorMessage(fieldError.getField(), fieldError.getDefaultMessage());
        }
        if (error instanceof ObjectError objectError) {
            return objectError.getDefaultMessage();
        }
        return formatErrorMessage(fallbackParamName, error.getDefaultMessage());
    }

    private String formatTypeMismatchMessage(String paramName, Class<?> requiredType, Object rejectedValue) {
        if (requiredType == null) {
            return "Parameter '%s' has invalid value '%s'".formatted(paramName, rejectedValue);
        }
        if (Instant.class.isAssignableFrom(requiredType)) {
            return "Parameter '%s' must be a valid date in ISO-8601 format (got '%s')"
                    .formatted(paramName, rejectedValue);
        }
        if (requiredType.isEnum()) {
            String allowedValues = Arrays.toString(requiredType.getEnumConstants());
            return "Parameter '%s' has invalid value '%s'. Expected one of: %s"
                    .formatted(paramName, rejectedValue, allowedValues);
        }
        return "Parameter '%s' must be of type %s (got '%s')"
                .formatted(paramName, requiredType.getSimpleName(), rejectedValue);
    }

    private String formatErrorMessage(String paramName, String message) {
        return "Parameter '%s' %s".formatted(paramName, message);
    }

    private ResponseEntity<Object> buildValidationResponse(
            List<String> errors,
            HttpHeaders headers,
            HttpStatusCode status
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Validation failed");
        problem.setProperty("errors", errors);
        log.debug("Validation failed for request: {}", errors);
        return ResponseEntity.status(status).headers(headers).body(problem);
    }
}
