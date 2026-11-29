package com.gradeengine.funcoes;

import com.gradeengine.ContextoDeCalculo;
import com.gradeengine.ErroDeCalculo;
import com.gradeengine.Expr;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public final class FuncaoCoalesce implements Funcao {

    @Override
    public String nome() {
        return "coalesce";
    }

    @Override
    public List<String> aliases() {
        return List.of("padrao");
    }

    @Override
    public int aridadeMinima() {
        return 2;
    }

    @Override
    public int aridadeMaxima() {
        return 2;
    }

    @Override
    public String descricao() {
        return "Retorna o valor da variável ou um valor alternativo caso a nota não tenha sido informada.";
    }

    @Override
    public BigDecimal avaliarDecimal(List<Expr> args, ContextoDeCalculo contexto, StepDecimal step) throws ErroDeCalculo {
        Expr primeiro = args.get(0);
        if (primeiro instanceof Expr.Variavel v) {
            Optional<BigDecimal> valor = contexto.buscarDecimal(v.nome());
            if (valor.isPresent()) {
                return valor.get();
            }
            return step.avaliar(args.get(1));
        }
        return step.avaliar(primeiro);
    }

    @Override
    public double avaliarDouble(List<Expr> args, ContextoDeCalculo contexto, StepDouble step) throws ErroDeCalculo {
        Expr primeiro = args.get(0);
        if (primeiro instanceof Expr.Variavel v) {
            Optional<Double> valor = contexto.buscar(v.nome());
            if (valor.isPresent()) {
                return valor.get();
            }
            return step.avaliar(args.get(1));
        }
        return step.avaliar(primeiro);
    }
}
