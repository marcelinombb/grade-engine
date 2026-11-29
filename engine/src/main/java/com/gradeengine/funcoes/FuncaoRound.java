package com.gradeengine.funcoes;

import com.gradeengine.ContextoDeCalculo;
import com.gradeengine.ErroDeCalculo;
import com.gradeengine.Expr;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public final class FuncaoRound implements Funcao {

    @Override
    public String nome() {
        return "round";
    }

    @Override
    public int aridadeMinima() {
        return 1;
    }

    @Override
    public int aridadeMaxima() {
        return 2;
    }

    @Override
    public String descricao() {
        return "Arredonda um valor numérico para a quantidade de casas decimais especificada (padrão 0).";
    }

    @Override
    public BigDecimal avaliarDecimal(List<Expr> args, ContextoDeCalculo contexto, StepDecimal step) throws ErroDeCalculo {
        BigDecimal valor = step.avaliar(args.get(0));
        int casas = 0;
        if (args.size() > 1) {
            casas = (int) Math.round(step.avaliar(args.get(1)).doubleValue());
        }
        return valor.setScale(casas, RoundingMode.HALF_UP);
    }

    @Override
    public double avaliarDouble(List<Expr> args, ContextoDeCalculo contexto, StepDouble step) throws ErroDeCalculo {
        double valor = step.avaliar(args.get(0));
        int casas = 0;
        if (args.size() > 1) {
            casas = (int) Math.round(step.avaliar(args.get(1)));
        }
        return BigDecimal.valueOf(valor).setScale(casas, RoundingMode.HALF_UP).doubleValue();
    }
}
