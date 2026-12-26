package io.github.m1ffer.prices.api.request;

import io.github.m1ffer.prices.api.validation.ApiConstraints;
import jakarta.validation.constraints.Size;

public record AlgorithmRequest(
        @Size(max = ApiConstraints.ALGORITHM_NAME_MAX_LENGTH)
        String algorithm
) {}
