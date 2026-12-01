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
import java.math.MathContext;
import java.util.List;

/**
 * Função DSL {@code MEDIA(n1, n2, ...)} para cálculo de média aritmética simples.
 *
 * <p><b>Sintaxe:</b> {@code MEDIA(valor1, valor2, ...)} (mínimo de 1 argumento).</p>
 * <p><b>Comportamento:</b> soma todos os argumentos avaliados e divide pela quantidade
 * de argumentos utilizando precisão decimal ({@link MathContext#DECIMAL64}).</p>
 *
 * <p><b>Exemplo:</b> {@code MEDIA(P1, P2, P3)} equivale a {@code (P1 + P2 + P3) / 3}.</p>
 */
public final class FuncaoMedia implements Funcao {

    @Override
    public String nome() {
        return "media";
    }

    @Override
    public int aridadeMinima() {
        return 1;
    }

    @Override
    public String descricao() {
        return "Calcula a média aritmética dos valores fornecidos.";
    }

    @Override
    public BigDecimal avaliarDecimal(List<Expr> args, ContextoDeCalculo contexto, StepDecimal step) throws ErroDeCalculo {
        BigDecimal soma = BigDecimal.ZERO;
        for (Expr expr : args) {
            soma = soma.add(step.avaliar(expr));
        }
        return soma.divide(BigDecimal.valueOf(args.size()), MathContext.DECIMAL64);
    }

    @Override
    public double avaliarDouble(List<Expr> args, ContextoDeCalculo contexto, StepDouble step) throws ErroDeCalculo {
        double soma = 0.0;
        for (Expr expr : args) {
            soma += step.avaliar(expr);
        }
        return soma / args.size();
    }
}
