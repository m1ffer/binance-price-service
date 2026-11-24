package io.github.m1ffer.prices.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.NotBlank;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class Symbol {
    public static final int SYMBOL_MAX_LENGTH = 20;

    @NotBlank
    @Column(name = "symbol", nullable = false, length = SYMBOL_MAX_LENGTH)
    private String name;

    public Symbol(String symbol) {
        this.name = symbol;
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }

    @Override
    public boolean equals(Object o) {
        if (o == this) {
            return true;
        }
        if (!(o instanceof Symbol s)) {
            return false;
        }
        return name.equals(s.getName());
    }
}
