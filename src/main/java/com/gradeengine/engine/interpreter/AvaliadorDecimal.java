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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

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

    public static ResultadoSimulacao avaliarComTrilha(Expr expr, ContextoDeCalculo contexto, PoliticaArredondamento politica, CatalogoDeFuncoes catalogo) throws ErroDeCalculo {
        List<PassoDeCalculo> passos = new ArrayList<>();
        BigDecimal bruto = avaliarRastreado(expr, contexto, catalogo, passos);
        BigDecimal arredondado = bruto.setScale(politica.precisao(), politica.modo());
        if (bruto.compareTo(arredondado) != 0 || passos.isEmpty()) {
            passos.add(new PassoDeCalculo(
                "Arredondamento (" + politica.precisao() + " casa(s), " + politica.modo() + ")",
                formatarNumero(bruto) + " → " + arredondado.toPlainString(),
                "ARREDONDAMENTO"
            ));
        }
        return new ResultadoSimulacao(arredondado, List.copyOf(passos));
    }

    private static BigDecimal avaliarRastreado(Expr expr, ContextoDeCalculo contexto, CatalogoDeFuncoes catalogo, List<PassoDeCalculo> passos) throws ErroDeCalculo {
        return switch (expr) {
            case Expr.Numero n -> BigDecimal.valueOf(n.valor());
            case Expr.Variavel v -> contexto.buscarDecimal(v.nome())
                .orElseThrow(() -> new ErroDeCalculo.VariavelInexistente(v.nome()));
            case Expr.Soma s -> {
                BigDecimal esq = avaliarRastreado(s.esquerda(), contexto, catalogo, passos);
                BigDecimal dir = avaliarRastreado(s.direita(), contexto, catalogo, passos);
                BigDecimal res = esq.add(dir);
                passos.add(new PassoDeCalculo(formatarExpr(s), formatarNumero(res), "OPERACAO"));
                yield res;
            }
            case Expr.Subtracao s -> {
                BigDecimal esq = avaliarRastreado(s.esquerda(), contexto, catalogo, passos);
                BigDecimal dir = avaliarRastreado(s.direita(), contexto, catalogo, passos);
                BigDecimal res = esq.subtract(dir);
                passos.add(new PassoDeCalculo(formatarExpr(s), formatarNumero(res), "OPERACAO"));
                yield res;
            }
            case Expr.Multiplicacao m -> {
                BigDecimal esq = avaliarRastreado(m.esquerda(), contexto, catalogo, passos);
                BigDecimal dir = avaliarRastreado(m.direita(), contexto, catalogo, passos);
                BigDecimal res = esq.multiply(dir);
                passos.add(new PassoDeCalculo(formatarExpr(m), formatarNumero(res), "OPERACAO"));
                yield res;
            }
            case Expr.Divisao d -> {
                BigDecimal esq = avaliarRastreado(d.esquerda(), contexto, catalogo, passos);
                BigDecimal divisor = avaliarRastreado(d.direita(), contexto, catalogo, passos);
                if (divisor.compareTo(BigDecimal.ZERO) == 0) {
                    throw new ErroDeCalculo.DivisaoPorZero();
                }
                BigDecimal res = esq.divide(divisor, MathContext.DECIMAL64);
                passos.add(new PassoDeCalculo(formatarExpr(d), formatarNumero(res), "OPERACAO"));
                yield res;
            }
            case Expr.Bloco b -> {
                ContextoDeCalculo ctxLocal = contexto.copia();
                for (Expr.Atribuicao attr : b.declaracoes()) {
                    BigDecimal val = avaliarRastreado(attr.valor(), ctxLocal, catalogo, passos);
                    ctxLocal.adicionar(attr.nome(), val);
                    passos.add(new PassoDeCalculo(
                        "DEFINIR " + attr.nome() + " = " + formatarExpr(attr.valor()),
                        formatarNumero(val),
                        "VARIAVEL"
                    ));
                }
                yield avaliarRastreado(b.resultado(), ctxLocal, catalogo, passos);
            }
            case Expr.Funcao f -> {
                String fn = f.nome().toLowerCase(Locale.ROOT);
                if ("se".equals(fn) || "if".equals(fn)) {
                    boolean cond = avaliarCondicaoRastreada(f.args().get(0), contexto, catalogo, passos);
                    passos.add(new PassoDeCalculo(
                        "Condição: " + formatarExpr(f.args().get(0)),
                        cond ? "VERDADEIRO → ramo verdadeiro" : "FALSO → ramo falso",
                        "CONDICAO"
                    ));
                    Expr ramo = cond ? f.args().get(1) : f.args().get(2);
                    yield avaliarRastreado(ramo, contexto, catalogo, passos);
                }
                Funcao funcao = catalogo.buscar(f.nome())
                    .orElseThrow(ErroDeCalculo.FuncaoInvalida::new);
                BigDecimal res = funcao.avaliarDecimal(f.args(), contexto, e -> avaliarRastreado(e, contexto, catalogo, passos));
                passos.add(new PassoDeCalculo(formatarExpr(f), formatarNumero(res), "FUNCAO"));
                yield res;
            }
            default -> throw new ErroDeCalculo.ImpossivelAvaliar();
        };
    }

    private static boolean avaliarCondicaoRastreada(Expr condExpr, ContextoDeCalculo contexto, CatalogoDeFuncoes catalogo, List<PassoDeCalculo> passos) throws ErroDeCalculo {
        return switch (condExpr) {
            case Expr.Maior m -> avaliarRastreado(m.esquerda(), contexto, catalogo, passos)
                .compareTo(avaliarRastreado(m.direita(), contexto, catalogo, passos)) > 0;
            case Expr.MaiorIgual m -> avaliarRastreado(m.esquerda(), contexto, catalogo, passos)
                .compareTo(avaliarRastreado(m.direita(), contexto, catalogo, passos)) >= 0;
            case Expr.Menor m -> avaliarRastreado(m.esquerda(), contexto, catalogo, passos)
                .compareTo(avaliarRastreado(m.direita(), contexto, catalogo, passos)) < 0;
            case Expr.MenorIgual m -> avaliarRastreado(m.esquerda(), contexto, catalogo, passos)
                .compareTo(avaliarRastreado(m.direita(), contexto, catalogo, passos)) <= 0;
            case Expr.Igual i -> avaliarRastreado(i.esquerda(), contexto, catalogo, passos)
                .compareTo(avaliarRastreado(i.direita(), contexto, catalogo, passos)) == 0;
            case Expr.Diferente d -> avaliarRastreado(d.esquerda(), contexto, catalogo, passos)
                .compareTo(avaliarRastreado(d.direita(), contexto, catalogo, passos)) != 0;
            case Expr.LogicoE e -> avaliarCondicaoRastreada(e.esquerda(), contexto, catalogo, passos)
                && avaliarCondicaoRastreada(e.direita(), contexto, catalogo, passos);
            case Expr.LogicoOu o -> avaliarCondicaoRastreada(o.esquerda(), contexto, catalogo, passos)
                || avaliarCondicaoRastreada(o.direita(), contexto, catalogo, passos);
            case Expr.LogicoNao n -> !avaliarCondicaoRastreada(n.expr(), contexto, catalogo, passos);
            default -> throw new ErroDeCalculo.FuncaoInvalida();
        };
    }

    private static String formatarExpr(Expr expr) {
        return switch (expr) {
            case Expr.Numero n -> formatarNumero(BigDecimal.valueOf(n.valor()));
            case Expr.Variavel v -> v.nome();
            case Expr.Soma s -> formatarExpr(s.esquerda()) + " + " + formatarExpr(s.direita());
            case Expr.Subtracao s -> formatarExpr(s.esquerda()) + " - " + formatarExpr(s.direita());
            case Expr.Multiplicacao m -> formatarExpr(m.esquerda()) + " * " + formatarExpr(m.direita());
            case Expr.Divisao d -> formatarExpr(d.esquerda()) + " / " + formatarExpr(d.direita());
            case Expr.Maior m -> formatarExpr(m.esquerda()) + " > " + formatarExpr(m.direita());
            case Expr.Menor m -> formatarExpr(m.esquerda()) + " < " + formatarExpr(m.direita());
            case Expr.MaiorIgual m -> formatarExpr(m.esquerda()) + " >= " + formatarExpr(m.direita());
            case Expr.MenorIgual m -> formatarExpr(m.esquerda()) + " <= " + formatarExpr(m.direita());
            case Expr.Igual i -> formatarExpr(i.esquerda()) + " = " + formatarExpr(i.direita());
            case Expr.Diferente d -> formatarExpr(d.esquerda()) + " != " + formatarExpr(d.direita());
            case Expr.LogicoE e -> formatarExpr(e.esquerda()) + " E " + formatarExpr(e.direita());
            case Expr.LogicoOu o -> formatarExpr(o.esquerda()) + " OU " + formatarExpr(o.direita());
            case Expr.LogicoNao n -> "NAO (" + formatarExpr(n.expr()) + ")";
            case Expr.Bloco b -> b.declaracoes().stream()
                .map(a -> "DEFINIR " + a.nome() + " = " + formatarExpr(a.valor()))
                .collect(Collectors.joining("; ")) + "; " + formatarExpr(b.resultado());
            case Expr.Funcao f -> f.nome().toUpperCase(Locale.ROOT) + "("
                + f.args().stream().map(AvaliadorDecimal::formatarExpr).collect(Collectors.joining(", "))
                + ")";
        };
    }

    private static String formatarNumero(BigDecimal num) {
        BigDecimal stripped = num.stripTrailingZeros();
        if (stripped.scale() < 0) {
            return stripped.setScale(0).toPlainString();
        }
        return stripped.toPlainString();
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
            case Expr.Bloco b -> {
                ContextoDeCalculo ctxLocal = contexto.copia();
                for (Expr.Atribuicao attr : b.declaracoes()) {
                    BigDecimal val = avaliar(attr.valor(), ctxLocal, catalogo);
                    ctxLocal.adicionar(attr.nome(), val);
                }
                yield avaliar(b.resultado(), ctxLocal, catalogo);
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
