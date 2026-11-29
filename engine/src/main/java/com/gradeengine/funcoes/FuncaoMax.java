package com.gradeengine.funcoes;

import com.gradeengine.ContextoDeCalculo;
import com.gradeengine.ErroDeCalculo;
import com.gradeengine.Expr;

import java.math.BigDecimal;
import java.util.List;

public final class FuncaoMax implements Funcao {

    @Override
    public String nome() {
        return "max";
    }

    @Override
    public int aridadeMinima() {
        return 1;
    }

    @Override
    public String descricao() {
        return "Retorna o maior valor entre os argumentos fornecidos.";
    }

    @Override
    public BigDecimal avaliarDecimal(List<Expr> args, ContextoDeCalculo contexto, StepDecimal step) throws ErroDeCalculo {
        BigDecimal resultado = step.avaliar(args.get(0));
        for (int i = 1; i < args.size(); i++) {
            resultado = resultado.max(step.avaliar(args.get(i)));
        }
        return resultado;
    }

    @Override
    public double avaliarDouble(List<Expr> args, ContextoDeCalculo contexto, StepDouble step) throws ErroDeCalculo {
        double resultado = step.avaliar(args.get(0));
        for (int i = 1; i < args.size(); i++) {
            resultado = Math.max(resultado, step.avaliar(args.get(i)));
        }
        return resultado;
    }
}
