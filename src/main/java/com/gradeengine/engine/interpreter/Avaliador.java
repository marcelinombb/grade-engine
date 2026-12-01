package com.gradeengine.engine.interpreter;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;


public final class Avaliador {

    private Avaliador() {
    }

    public static double avaliar(Expr expr, ContextoDeCalculo contexto) throws ErroDeCalculo {
        return avaliar(expr, contexto, CatalogoDeFuncoes.padrao());
    }

    public static double avaliar(Expr expr, ContextoDeCalculo contexto, CatalogoDeFuncoes catalogo) throws ErroDeCalculo {
        return switch (expr) {
            case Expr.Numero n -> n.valor();
            case Expr.Variavel v -> contexto.buscar(v.nome())
                .orElseThrow(() -> new ErroDeCalculo.VariavelInexistente(v.nome()));
            case Expr.Soma s -> avaliar(s.esquerda(), contexto, catalogo) + avaliar(s.direita(), contexto, catalogo);
            case Expr.Subtracao s -> avaliar(s.esquerda(), contexto, catalogo) - avaliar(s.direita(), contexto, catalogo);
            case Expr.Multiplicacao m -> avaliar(m.esquerda(), contexto, catalogo) * avaliar(m.direita(), contexto, catalogo);
            case Expr.Divisao d -> {
                double divisor = avaliar(d.direita(), contexto, catalogo);
                if (divisor == 0.0) {
                    throw new ErroDeCalculo.DivisaoPorZero();
                }
                yield avaliar(d.esquerda(), contexto, catalogo) / divisor;
            }
            case Expr.Bloco b -> {
                ContextoDeCalculo ctxLocal = contexto.copia();
                for (Expr.Atribuicao attr : b.declaracoes()) {
                    double val = avaliar(attr.valor(), ctxLocal, catalogo);
                    ctxLocal.adicionar(attr.nome(), val);
                }
                yield avaliar(b.resultado(), ctxLocal, catalogo);
            }
            case Expr.Funcao f -> {
                Funcao funcao = catalogo.buscar(f.nome())
                    .orElseThrow(ErroDeCalculo.FuncaoInvalida::new);
                yield funcao.avaliarDouble(f.args(), contexto, e -> avaliar(e, contexto, catalogo));
            }
            default -> throw new ErroDeCalculo.ImpossivelAvaliar();
        };
    }
}
