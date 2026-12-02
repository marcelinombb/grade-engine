package com.gradeengine.formula.domain;

import java.util.Locale;

/**
 * Contrato de tipo de saída declarado por uma versão de fórmula.
 */
public enum TipoSaida {
    NUMERIC,
    CATEGORICAL;

    public static TipoSaida fromStringOrDefault(String valor) {
        if (valor == null || valor.isBlank()) {
            return NUMERIC;
        }
        return TipoSaida.valueOf(valor.trim().toUpperCase(Locale.ROOT));
    }
}
