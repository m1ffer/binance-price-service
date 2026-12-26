package io.github.m1ffer.prices.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.NotBlank;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
@EqualsAndHashCode
@ToString
public class Symbol {
    public static final int SYMBOL_MAX_LENGTH = 20;

    @NotBlank
    @Column(name = "symbol", nullable = false, length = SYMBOL_MAX_LENGTH)
    private String name;

    public Symbol(String name) {
        this.name = name;
    }
}
