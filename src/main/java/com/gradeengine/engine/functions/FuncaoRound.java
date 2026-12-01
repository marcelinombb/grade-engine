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
import java.math.RoundingMode;
import java.util.List;

/**
 * Função DSL {@code ARRED(valor[, casas])} para arredondamento decimal explícito dentro de expressões.
 *
 * <p><b>Aliases:</b> {@code ROUND}.</p>
 * <p><b>Sintaxe:</b> aceita 1 ou 2 argumentos: o valor numérico a arredondar e, opcionalmente,
 * o número de casas decimais (padrão {@code 0}).</p>
 * <p><b>Comportamento:</b> aplica arredondamento {@link RoundingMode#HALF_UP} sobre o valor avaliado.</p>
 *
 * <p><b>Exemplo:</b> {@code ARRED((P1 * 2 + P2 * 3 + TRAB) / 6, 2)}.</p>
 */
public final class FuncaoRound implements Funcao {

    @Override
    public String nome() {
        return "arred";
    }

    @Override
    public List<String> aliases() {
        return List.of("round");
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
