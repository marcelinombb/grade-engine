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

/**
 * Função DSL {@code MIN(n1, n2, ...)} que retorna o menor valor entre os argumentos fornecidos.
 *
 * <p><b>Aliases:</b> {@code MINIMO}, {@code MÍNIMO}, {@code MENOR}.</p>
 * <p><b>Sintaxe:</b> {@code MIN(valor1, valor2, ...)} (mínimo de 1 argumento).</p>
 * <p><b>Exemplo:</b> {@code MINIMO(P1, P2, P3)} retorna a menor das três provas.</p>
 */
public final class FuncaoMin implements Funcao {

    @Override
    public String nome() {
        return "min";
    }

    @Override
    public List<String> aliases() {
        return List.of("minimo", "mínimo", "menor");
    }

    @Override
    public int aridadeMinima() {
        return 1;
    }

    @Override
    public String descricao() {
        return "Retorna o menor valor entre os argumentos fornecidos.";
    }

    @Override
    public BigDecimal avaliarDecimal(List<Expr> args, ContextoDeCalculo contexto, StepDecimal step) throws ErroDeCalculo {
        BigDecimal resultado = step.avaliar(args.get(0));
        for (int i = 1; i < args.size(); i++) {
            resultado = resultado.min(step.avaliar(args.get(i)));
        }
        return resultado;
    }

    @Override
    public double avaliarDouble(List<Expr> args, ContextoDeCalculo contexto, StepDouble step) throws ErroDeCalculo {
        double resultado = step.avaliar(args.get(0));
        for (int i = 1; i < args.size(); i++) {
            resultado = Math.min(resultado, step.avaliar(args.get(i)));
        }
        return resultado;
    }
}
