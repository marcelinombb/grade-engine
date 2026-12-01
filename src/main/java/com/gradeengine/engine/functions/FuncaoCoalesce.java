package com.gradeengine.engine.functions;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.interpreter.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;


import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Função DSL {@code COALESCE(valor, valor_padrao)} para tratamento seguro de notas ausentes.
 *
 * <p><b>Aliases:</b> {@code PADRAO}.</p>
 * <p><b>Sintaxe:</b> exige exatamente 2 argumentos: a expressão/variável principal e o valor alternativo.</p>
 * <p><b>Comportamento:</b> tenta avaliar o primeiro argumento; caso a variável não tenha sido informada
 * no {@link ContextoDeCalculo}, retorna o segundo argumento sem interromper o cálculo.</p>
 *
 * <p><b>Exemplo:</b> {@code COALESCE(REC, 0)} assume {@code 0} quando o aluno não realizou recuperação.</p>
 */
public final class FuncaoCoalesce implements Funcao {

    @Override
    public String nome() {
        return "coalesce";
    }

    @Override
    public List<String> aliases() {
        return List.of("padrao", "se_vazio");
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
