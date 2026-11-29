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


import java.math.BigDecimal;
import java.math.MathContext;

public final class AvaliadorDecimal {

    private AvaliadorDecimal() {
    }

    public static BigDecimal avaliar(Expr expr, ContextoDeCalculo contexto, PoliticaArredondamento politica) throws ErroDeCalculo {
        return avaliar(expr, contexto, politica, CatalogoDeFuncoes.padrao());
    }

    public static BigDecimal avaliar(Expr expr, ContextoDeCalculo contexto, PoliticaArredondamento politica, CatalogoDeFuncoes catalogo) throws ErroDeCalculo {
        BigDecimal resultadoBruto = avaliar(expr, contexto, catalogo);
        return resultadoBruto.setScale(politica.precisao(), politica.modo());
    }

    static BigDecimal avaliar(Expr expr, ContextoDeCalculo contexto, CatalogoDeFuncoes catalogo) throws ErroDeCalculo {
        return switch (expr) {
            case Expr.Numero n -> BigDecimal.valueOf(n.valor());
            case Expr.Variavel v -> contexto.buscarDecimal(v.nome())
                .orElseThrow(() -> new ErroDeCalculo.VariavelInexistente(v.nome()));
            case Expr.Soma s -> avaliar(s.esquerda(), contexto, catalogo).add(avaliar(s.direita(), contexto, catalogo));
            case Expr.Subtracao s -> avaliar(s.esquerda(), contexto, catalogo).subtract(avaliar(s.direita(), contexto, catalogo));
            case Expr.Multiplicacao m -> avaliar(m.esquerda(), contexto, catalogo).multiply(avaliar(m.direita(), contexto, catalogo));
            case Expr.Divisao d -> {
                BigDecimal divisor = avaliar(d.direita(), contexto, catalogo);
                if (divisor.compareTo(BigDecimal.ZERO) == 0) {
                    throw new ErroDeCalculo.DivisaoPorZero();
                }
                yield avaliar(d.esquerda(), contexto, catalogo).divide(divisor, MathContext.DECIMAL64);
            }
            case Expr.Funcao f -> {
                Funcao funcao = catalogo.buscar(f.nome())
                    .orElseThrow(ErroDeCalculo.FuncaoInvalida::new);
                yield funcao.avaliarDecimal(f.args(), contexto, e -> avaliar(e, contexto, catalogo));
            }
            default -> throw new ErroDeCalculo.ImpossivelAvaliar();
        };
    }
}
