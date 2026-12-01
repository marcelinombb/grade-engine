package com.gradeengine.engine.functions;

import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.interpreter.ContextoDeCalculo;
import com.gradeengine.engine.interpreter.ErroDeCalculo;

import java.math.BigDecimal;
import java.util.List;

public final class FuncaoSoma implements Funcao {

    @Override
    public String nome() {
        return "soma";
    }

    @Override
    public List<String> aliases() {
        return List.of("sum");
    }

    @Override
    public int aridadeMinima() {
        return 1;
    }

    @Override
    public String descricao() {
        return "Calcula a soma aritmética de todos os argumentos fornecidos.";
    }

    @Override
    public BigDecimal avaliarDecimal(List<Expr> args, ContextoDeCalculo contexto, StepDecimal step) throws ErroDeCalculo {
        BigDecimal total = BigDecimal.ZERO;
        for (Expr expr : args) {
            total = total.add(step.avaliar(expr));
        }
        return total;
    }

    @Override
    public double avaliarDouble(List<Expr> args, ContextoDeCalculo contexto, StepDouble step) throws ErroDeCalculo {
        double total = 0.0;
        for (Expr expr : args) {
            total += step.avaliar(expr);
        }
        return total;
    }
}
