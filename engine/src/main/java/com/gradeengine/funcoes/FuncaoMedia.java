package com.gradeengine.funcoes;

import com.gradeengine.ContextoDeCalculo;
import com.gradeengine.ErroDeCalculo;
import com.gradeengine.Expr;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;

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
