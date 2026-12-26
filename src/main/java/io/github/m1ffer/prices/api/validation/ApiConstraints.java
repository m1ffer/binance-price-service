package io.github.m1ffer.prices.api.validation;

import java.time.Instant;

public final class ApiConstraints {
    public static final String DEFAULT_PAGE_SIZE = "20";
    public static final int MAX_PAGE_SIZE = 100;
    public static final int MAX_SYMBOLS_COUNT = 100;
    public static final String DEFAULT_SORT_DIRECTION = "DESC";
    public static final String MIN_SUPPORTED_DATE_STRING = "0000-01-01T00:00:00Z";
    public static final String MAX_SUPPORTED_DATE_STRING = "9999-12-31T23:59:59Z";
    public static final Instant MIN_SUPPORTED_DATE = Instant.parse(MIN_SUPPORTED_DATE_STRING);
    public static final Instant MAX_SUPPORTED_DATE = Instant.parse(MAX_SUPPORTED_DATE_STRING);
    public static final int ALGORITHM_NAME_MAX_LENGTH = 100;

    private ApiConstraints() {}
}
