package com.gradeengine.engine.functions;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.interpreter.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;


import java.math.BigDecimal;
import java.util.List;

/**
 * Contrato para definição de funções matemáticas e lógicas suportadas pelo motor.
 */
public interface Funcao {

    /**
     * Nome canônico em minúsculas (ex: "media", "se", "min", "max", "coalesce", "round").
     */
    String nome();

    /**
     * Nomes alternativos ou aliases aceitos (ex: "if" para "se", "padrao" para "coalesce").
     */
    default List<String> aliases() {
        return List.of();
    }

    /**
     * Quantidade mínima de argumentos esperada.
     */
    int aridadeMinima();

    /**
     * Quantidade máxima de argumentos permitida (padrão ilimitado).
     */
    default int aridadeMaxima() {
        return Integer.MAX_VALUE;
    }

    /**
     * Descrição funcional para metadados e documentação do Formula Studio.
     */
    default String descricao() {
        return "";
    }

    /**
     * Validação sintática e semântica realizada durante o parse.
     */
    default void validarParse(List<Expr> args) throws ErroDeParse {
        if (args.size() < aridadeMinima()) {
            throw new ErroDeParse.QuantidadeDeArgumentosInvalida(
                args.size() + " argumentos encontrados, onde no mínimo " + aridadeMinima()
                    + " eram esperados para " + nome() + "(...)."
            );
        }
        if (args.size() > aridadeMaxima()) {
            throw new ErroDeParse.QuantidadeDeArgumentosInvalida(
                args.size() + " argumentos encontrados, mas no máximo " + aridadeMaxima()
                    + " eram esperados para " + nome() + "(...)."
            );
        }
    }

    @FunctionalInterface
    interface StepDecimal {
        BigDecimal avaliar(Expr expr) throws ErroDeCalculo;
    }

    @FunctionalInterface
    interface StepDouble {
        double avaliar(Expr expr) throws ErroDeCalculo;
    }

    /**
     * Execução com aritmética decimal exata (BigDecimal).
     */
    BigDecimal avaliarDecimal(List<Expr> args, ContextoDeCalculo contexto, StepDecimal step) throws ErroDeCalculo;

    /**
     * Execução com tipo primitivo double (mantido para retrocompatibilidade).
     */
    double avaliarDouble(List<Expr> args, ContextoDeCalculo contexto, StepDouble step) throws ErroDeCalculo;
}
