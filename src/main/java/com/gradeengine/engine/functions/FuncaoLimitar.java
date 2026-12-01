package com.gradeengine.engine.functions;

import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.interpreter.ContextoDeCalculo;
import com.gradeengine.engine.interpreter.ErroDeCalculo;

import java.math.BigDecimal;
import java.util.List;

public final class FuncaoLimitar implements Funcao {

    @Override
    public String nome() {
        return "limitar";
    }

    @Override
    public List<String> aliases() {
        return List.of("clamp");
    }

    @Override
    public int aridadeMinima() {
        return 3;
    }

    @Override
    public int aridadeMaxima() {
        return 3;
    }

    @Override
    public String descricao() {
        return "Limita um valor numérico ao intervalo fechado [min, max], evitando notas fora da escala.";
    }

    @Override
    public BigDecimal avaliarDecimal(List<Expr> args, ContextoDeCalculo contexto, StepDecimal step) throws ErroDeCalculo {
        BigDecimal valor = step.avaliar(args.get(0));
        BigDecimal min = step.avaliar(args.get(1));
        BigDecimal max = step.avaliar(args.get(2));
        if (valor.compareTo(min) < 0) return min;
        if (valor.compareTo(max) > 0) return max;
        return valor;
    }

    @Override
    public double avaliarDouble(List<Expr> args, ContextoDeCalculo contexto, StepDouble step) throws ErroDeCalculo {
        double valor = step.avaliar(args.get(0));
        double min = step.avaliar(args.get(1));
        double max = step.avaliar(args.get(2));
        return Math.max(min, Math.min(max, valor));
    }
}
