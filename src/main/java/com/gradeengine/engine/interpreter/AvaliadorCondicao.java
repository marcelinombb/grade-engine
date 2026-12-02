package com.gradeengine.engine.interpreter;

import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.functions.Funcao;

/**
 * Helper compartilhado para avaliação determinística de condições relacionais e lógicas
 * sobre subexpressões decimais, utilizado tanto pelo caminho numérico ({@link com.gradeengine.engine.functions.FuncaoSe})
 * quanto pelo caminho categórico ({@link AvaliadorFormula}).
 */
public final class AvaliadorCondicao {

    private AvaliadorCondicao() {
    }

    public static boolean avaliar(Expr condExpr, Funcao.StepDecimal step) throws ErroDeCalculo {
        return switch (condExpr) {
            case Expr.Maior m -> step.avaliar(m.esquerda()).compareTo(step.avaliar(m.direita())) > 0;
            case Expr.MaiorIgual m -> step.avaliar(m.esquerda()).compareTo(step.avaliar(m.direita())) >= 0;
            case Expr.Menor m -> step.avaliar(m.esquerda()).compareTo(step.avaliar(m.direita())) < 0;
            case Expr.MenorIgual m -> step.avaliar(m.esquerda()).compareTo(step.avaliar(m.direita())) <= 0;
            case Expr.Igual i -> step.avaliar(i.esquerda()).compareTo(step.avaliar(i.direita())) == 0;
            case Expr.Diferente d -> step.avaliar(d.esquerda()).compareTo(step.avaliar(d.direita())) != 0;
            case Expr.LogicoE e -> avaliar(e.esquerda(), step) && avaliar(e.direita(), step);
            case Expr.LogicoOu o -> avaliar(o.esquerda(), step) || avaliar(o.direita(), step);
            case Expr.LogicoNao n -> !avaliar(n.expr(), step);
            default -> throw new ErroDeCalculo.FuncaoInvalida();
        };
    }
}
