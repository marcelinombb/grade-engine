package com.gradeengine.platform.domain;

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
