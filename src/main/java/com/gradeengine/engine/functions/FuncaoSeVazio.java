package com.gradeengine.engine.functions;

import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.interpreter.ContextoDeCalculo;
import com.gradeengine.engine.interpreter.ErroDeCalculo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Função DSL {@code SE_VAZIO(valor, valor_padrao)} para tratamento seguro de notas ausentes.
 *
 * <p><b>Sintaxe:</b> exige exatamente 2 argumentos: a variável/expressão principal e o valor alternativo.</p>
 * <p><b>Comportamento:</b> verifica se a variável informada no primeiro argumento existe no
 * {@link ContextoDeCalculo}; caso esteja ausente ou vazia, avalia e retorna o segundo argumento
 * sem interromper o cálculo.</p>
 *
 * <p><b>Exemplo:</b> {@code SE_VAZIO(REC, 0)} assume {@code 0} quando o aluno não realizou recuperação.</p>
 */
public final class FuncaoSeVazio implements Funcao {

    @Override
    public String nome() {
        return "se_vazio";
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
