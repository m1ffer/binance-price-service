package io.github.m1ffer.prices.api.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.Instant;

public class SupportedDateValidator implements ConstraintValidator<SupportedDate, Instant> {
    @Override
    public boolean isValid(Instant value, ConstraintValidatorContext context) {
        return value == null
                || (!value.isBefore(ApiConstraints.MIN_SUPPORTED_DATE)
                && !value.isAfter(ApiConstraints.MAX_SUPPORTED_DATE));
    }
}
