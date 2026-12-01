package com.gradeengine.formula.domain;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

/**
 * Contrato de uma variável de entrada esperada pela fórmula.
 */
public record DefinicaoInput(
    String nome,
    String tipo,
    BigDecimal min,
    BigDecimal max,
    boolean obrigatorio,
    String descricao
) {
    @JsonProperty("type")
    public String type() {
        return tipo;
    }

    @JsonProperty("required")
    public boolean required() {
        return obrigatorio;
    }

    @JsonProperty("description")
    public String description() {
        return descricao;
    }

    public static DefinicaoInput decimalObrigatorio(String nome, double min, double max, String descricao) {
        return new DefinicaoInput(
            nome,
            "DECIMAL",
            BigDecimal.valueOf(min),
            BigDecimal.valueOf(max),
            true,
            descricao
        );
    }

    public static DefinicaoInput decimalOpcional(String nome, double min, double max, String descricao) {
        return new DefinicaoInput(
            nome,
            "DECIMAL",
            BigDecimal.valueOf(min),
            BigDecimal.valueOf(max),
            false,
            descricao
        );
    }
}
