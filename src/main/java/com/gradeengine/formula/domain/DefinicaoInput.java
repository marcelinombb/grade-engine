package com.gradeengine.formula.domain;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.interpreter.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.infrastructure.persistence.*;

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
