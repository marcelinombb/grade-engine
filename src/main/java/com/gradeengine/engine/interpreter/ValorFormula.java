package com.gradeengine.engine.interpreter;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Representa o resultado discriminado de avaliação de uma fórmula do Grade Engine:
 * ou um valor decimal exato ({@link ValorDecimal}) ou uma situação/conceito textual ({@link ValorTexto}).
 */
public sealed interface ValorFormula {

    record ValorDecimal(BigDecimal valor) implements ValorFormula {
        public ValorDecimal {
            Objects.requireNonNull(valor, "valor decimal não pode ser nulo");
        }
    }

    record ValorTexto(String valor) implements ValorFormula {
        public ValorTexto {
            Objects.requireNonNull(valor, "valor textual não pode ser nulo");
        }
    }

    default boolean isDecimal() {
        return this instanceof ValorDecimal;
    }

    default boolean isTexto() {
        return this instanceof ValorTexto;
    }

    default BigDecimal comoDecimal() {
        if (this instanceof ValorDecimal d) {
            return d.valor();
        }
        throw new IllegalStateException("O resultado é textual e não pode ser lido como BigDecimal");
    }

    default String comoTexto() {
        if (this instanceof ValorTexto t) {
            return t.valor();
        }
        throw new IllegalStateException("O resultado é decimal e não pode ser lido como texto");
    }
}
