package io.github.m1ffer.prices.api.advice;

import io.github.m1ffer.prices.api.PriceController;
import io.github.m1ffer.prices.exception.AlgorithmNotFoundException;
import io.github.m1ffer.prices.exception.SymbolNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@Order(Ordered.LOWEST_PRECEDENCE)
@RestControllerAdvice(basePackageClasses = PriceController.class)
public class GlobalExceptionHandler {
    @ExceptionHandler({SymbolNotFoundException.class, AlgorithmNotFoundException.class})
    public ProblemDetail handleNotFoundAsBadRequest(RuntimeException e) {
        log.debug(e.getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnhandledException(Exception e) {
        log.error("Unhandled internal server error occurred", e);
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error");
    }
}
