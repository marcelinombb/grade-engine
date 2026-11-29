package com.gradeengine.engine.interpreter;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;

import java.math.RoundingMode;
import java.util.Objects;

/**
 * Define a política explícita de precisão decimal e modo de arredondamento
 * para avaliações de fórmulas acadêmicas.
 */
public record PoliticaArredondamento(int precisao, RoundingMode modo) {

    public PoliticaArredondamento {
        if (precisao < 0) {
            throw new IllegalArgumentException("Precisão não pode ser negativa: " + precisao);
        }
        Objects.requireNonNull(modo, "Modo de arredondamento não pode ser nulo");
    }

    /**
     * Padrão escolar mais frequente: 1 casa decimal com arredondamento metade para cima (HALF_UP).
     * Exemplo: 6.75 vira 6.8.
     */
    public static PoliticaArredondamento padrao() {
        return new PoliticaArredondamento(1, RoundingMode.HALF_UP);
    }

    /**
     * Precisão de duas casas decimais com HALF_UP (comum em notas de 0 a 100 ou universidades).
     */
    public static PoliticaArredondamento duasCasas() {
        return new PoliticaArredondamento(2, RoundingMode.HALF_UP);
    }

    /**
     * Truncamento simples na primeira casa decimal.
     */
    public static PoliticaArredondamento truncamento() {
        return new PoliticaArredondamento(1, RoundingMode.FLOOR);
    }
}
