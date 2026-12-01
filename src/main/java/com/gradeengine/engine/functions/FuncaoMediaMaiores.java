package com.gradeengine.engine.functions;

import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.interpreter.ContextoDeCalculo;
import com.gradeengine.engine.interpreter.ErroDeCalculo;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class FuncaoMediaMaiores implements Funcao {

    @Override
    public String nome() {
        return "media_maiores";
    }

    @Override
    public int aridadeMinima() {
        return 2;
    }

    @Override
    public String descricao() {
        return "Calcula a média aritmética das N maiores notas fornecidas (ex: MEDIA_MAIORES(2, P1, P2, P3)).";
    }

    @Override
    public BigDecimal avaliarDecimal(List<Expr> args, ContextoDeCalculo contexto, StepDecimal step) throws ErroDeCalculo {
        int quantidade = (int) Math.round(step.avaliar(args.get(0)).doubleValue());
        int totalNotas = args.size() - 1;
        if (quantidade <= 0) {
            throw new ErroDeCalculo.FuncaoInvalida();
        }
        int n = Math.min(quantidade, totalNotas);

        List<BigDecimal> valores = new ArrayList<>(totalNotas);
        for (int i = 1; i < args.size(); i++) {
            valores.add(step.avaliar(args.get(i)));
        }
        valores.sort(Comparator.reverseOrder());

        BigDecimal soma = BigDecimal.ZERO;
        for (int i = 0; i < n; i++) {
            soma = soma.add(valores.get(i));
        }
        return soma.divide(BigDecimal.valueOf(n), MathContext.DECIMAL64);
    }

    @Override
    public double avaliarDouble(List<Expr> args, ContextoDeCalculo contexto, StepDouble step) throws ErroDeCalculo {
        int quantidade = (int) Math.round(step.avaliar(args.get(0)));
        int totalNotas = args.size() - 1;
        if (quantidade <= 0) {
            throw new ErroDeCalculo.FuncaoInvalida();
        }
        int n = Math.min(quantidade, totalNotas);

        List<Double> valores = new ArrayList<>(totalNotas);
        for (int i = 1; i < args.size(); i++) {
            valores.add(step.avaliar(args.get(i)));
        }
        valores.sort(Comparator.reverseOrder());

        double soma = 0.0;
        for (int i = 0; i < n; i++) {
            soma += valores.get(i);
        }
        return soma / n;
    }
}
