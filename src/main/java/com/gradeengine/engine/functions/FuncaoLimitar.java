package com.gradeengine.engine.functions;

import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.interpreter.ContextoDeCalculo;
import com.gradeengine.engine.interpreter.ErroDeCalculo;

import java.math.BigDecimal;
import java.util.List;

/**
 * Função DSL {@code LIMITAR(valor, min, max)} para restringir um resultado a um intervalo fechado.
 *
 * <p><b>Aliases:</b> {@code CLAMP}.</p>
 * <p><b>Sintaxe:</b> exige exatamente 3 argumentos: {@code valor}, limite inferior ({@code min})
 * e limite superior ({@code max}).</p>
 * <p><b>Comportamento:</b> retorna {@code min} se {@code valor < min}, {@code max} se
 * {@code valor > max}, ou o próprio {@code valor} caso esteja dentro da faixa {@code [min, max]}.</p>
 *
 * <p><b>Exemplo:</b> {@code LIMITAR(MEDIA(P1, P2) + COALESCE(BONUS, 0), 0, 10)} garante teto 10.</p>
 */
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
