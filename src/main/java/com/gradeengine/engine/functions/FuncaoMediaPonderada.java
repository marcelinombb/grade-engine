package com.gradeengine.engine.functions;

import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.interpreter.ContextoDeCalculo;
import com.gradeengine.engine.interpreter.ErroDeCalculo;
import com.gradeengine.engine.parser.ErroDeParse;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;

/**
 * Função DSL {@code MEDIA_PONDERADA(n1, p1, n2, p2, ...)} para cálculo de média ponderada
 * sem necessidade de somar manualmente o denominador dos pesos.
 *
 * <p><b>Sintaxe:</b> exige número par de argumentos (mínimo de 2), organizados em pares
 * {@code (valor, peso)}.</p>
 *
 * <p><b>Comportamento e casos de borda:</b></p>
 * <ul>
 *   <li>Lança {@link ErroDeParse.ArgumentoInvalido} se o número de argumentos for ímpar.</li>
 *   <li>Lança {@link ErroDeCalculo.DivisaoPorZero} se a soma dos pesos for igual a zero.</li>
 *   <li>Calcula {@code soma(valor_i * peso_i) / soma(peso_i)} em precisão {@link MathContext#DECIMAL64}.</li>
 * </ul>
 *
 * <p><b>Exemplo:</b> {@code MEDIA_PONDERADA(P1, 2, P2, 3, TRAB, 1)} equivale a
 * {@code (P1 * 2 + P2 * 3 + TRAB * 1) / 6}.</p>
 */
public final class FuncaoMediaPonderada implements Funcao {

    @Override
    public String nome() {
        return "media_ponderada";
    }

    @Override
    public int aridadeMinima() {
        return 2;
    }

    @Override
    public String descricao() {
        return "Calcula a média ponderada a partir de pares (valor, peso), somando os pesos automaticamente.";
    }

    @Override
    public void validarParse(List<Expr> args) throws ErroDeParse {
        Funcao.super.validarParse(args);
        if (args.size() % 2 != 0) {
            throw new ErroDeParse.ArgumentoInvalido(
                "MEDIA_PONDERADA exige pares (nota, peso), mas recebeu " + args.size() + " argumento(s)."
            );
        }
    }

    @Override
    public BigDecimal avaliarDecimal(List<Expr> args, ContextoDeCalculo contexto, StepDecimal step) throws ErroDeCalculo {
        BigDecimal somaPonderada = BigDecimal.ZERO;
        BigDecimal somaPesos = BigDecimal.ZERO;

        for (int i = 0; i < args.size(); i += 2) {
            BigDecimal valor = step.avaliar(args.get(i));
            BigDecimal peso = step.avaliar(args.get(i + 1));
            somaPonderada = somaPonderada.add(valor.multiply(peso));
            somaPesos = somaPesos.add(peso);
        }

        if (somaPesos.compareTo(BigDecimal.ZERO) == 0) {
            throw new ErroDeCalculo.DivisaoPorZero();
        }
        return somaPonderada.divide(somaPesos, MathContext.DECIMAL64);
    }

    @Override
    public double avaliarDouble(List<Expr> args, ContextoDeCalculo contexto, StepDouble step) throws ErroDeCalculo {
        double somaPonderada = 0.0;
        double somaPesos = 0.0;

        for (int i = 0; i < args.size(); i += 2) {
            double valor = step.avaliar(args.get(i));
            double peso = step.avaliar(args.get(i + 1));
            somaPonderada += valor * peso;
            somaPesos += peso;
        }

        if (somaPesos == 0.0) {
            throw new ErroDeCalculo.DivisaoPorZero();
        }
        return somaPonderada / somaPesos;
    }
}
