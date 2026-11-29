package com.gradeengine;

import com.gradeengine.funcoes.CatalogoDeFuncoes;
import com.gradeengine.funcoes.Funcao;

import java.math.BigDecimal;
import java.math.MathContext;

final class AvaliadorDecimal {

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
