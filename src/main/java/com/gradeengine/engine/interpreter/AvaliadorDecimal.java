package com.gradeengine.engine.interpreter;

import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.functions.CatalogoDeFuncoes;
import com.gradeengine.engine.functions.Funcao;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public final class AvaliadorDecimal {

    private AvaliadorDecimal() {
    }

    public static BigDecimal avaliar(Expr expr, ContextoDeCalculo contexto) throws ErroDeCalculo {
        return avaliar(expr, contexto, CatalogoDeFuncoes.padrao());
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
        BigDecimal bruto = avaliarInterno(expr, contexto, catalogo, passos);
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

    static BigDecimal avaliar(Expr expr, ContextoDeCalculo contexto, CatalogoDeFuncoes catalogo) throws ErroDeCalculo {
        return avaliarInterno(expr, contexto, catalogo, null);
    }

    static BigDecimal avaliarInterno(Expr expr, ContextoDeCalculo contexto, CatalogoDeFuncoes catalogo, List<PassoDeCalculo> passos) throws ErroDeCalculo {
        return switch (expr) {
            case Expr.Numero n -> BigDecimal.valueOf(n.valor());
            case Expr.Texto t -> throw new ErroDeCalculo.TipoDeSaidaIncompativel();
            case Expr.Variavel v -> contexto.buscarDecimal(v.nome())
                .orElseThrow(() -> new ErroDeCalculo.VariavelInexistente(v.nome()));
            case Expr.Soma s -> {
                BigDecimal esq = avaliarInterno(s.esquerda(), contexto, catalogo, passos);
                BigDecimal dir = avaliarInterno(s.direita(), contexto, catalogo, passos);
                BigDecimal res = esq.add(dir);
                if (passos != null) {
                    passos.add(new PassoDeCalculo(formatarExpr(s), formatarNumero(res), "OPERACAO"));
                }
                yield res;
            }
            case Expr.Subtracao s -> {
                BigDecimal esq = avaliarInterno(s.esquerda(), contexto, catalogo, passos);
                BigDecimal dir = avaliarInterno(s.direita(), contexto, catalogo, passos);
                BigDecimal res = esq.subtract(dir);
                if (passos != null) {
                    passos.add(new PassoDeCalculo(formatarExpr(s), formatarNumero(res), "OPERACAO"));
                }
                yield res;
            }
            case Expr.Multiplicacao m -> {
                BigDecimal esq = avaliarInterno(m.esquerda(), contexto, catalogo, passos);
                BigDecimal dir = avaliarInterno(m.direita(), contexto, catalogo, passos);
                BigDecimal res = esq.multiply(dir);
                if (passos != null) {
                    passos.add(new PassoDeCalculo(formatarExpr(m), formatarNumero(res), "OPERACAO"));
                }
                yield res;
            }
            case Expr.Divisao d -> {
                BigDecimal divisor = avaliarInterno(d.direita(), contexto, catalogo, passos);
                if (divisor.compareTo(BigDecimal.ZERO) == 0) {
                    throw new ErroDeCalculo.DivisaoPorZero();
                }
                BigDecimal esq = avaliarInterno(d.esquerda(), contexto, catalogo, passos);
                BigDecimal res = esq.divide(divisor, MathContext.DECIMAL64);
                if (passos != null) {
                    passos.add(new PassoDeCalculo(formatarExpr(d), formatarNumero(res), "OPERACAO"));
                }
                yield res;
            }
            case Expr.Bloco b -> {
                ContextoDeCalculo ctxLocal = contexto.copia();
                for (Expr.Atribuicao attr : b.declaracoes()) {
                    BigDecimal val = avaliarInterno(attr.valor(), ctxLocal, catalogo, passos);
                    ctxLocal.adicionar(attr.nome(), val);
                    if (passos != null) {
                        passos.add(new PassoDeCalculo(
                            "DEFINIR " + attr.nome() + " = " + formatarExpr(attr.valor()),
                            formatarNumero(val),
                            "VARIAVEL"
                        ));
                    }
                }
                yield avaliarInterno(b.resultado(), ctxLocal, catalogo, passos);
            }
            case Expr.Caso c -> {
                for (Expr.Quando ramo : c.ramos()) {
                    boolean cond = AvaliadorCondicao.avaliar(
                        ramo.condicao(),
                        sub -> avaliarInterno(sub, contexto, catalogo, passos)
                    );
                    if (passos != null) {
                        passos.add(new PassoDeCalculo(
                            "Quando: " + formatarExpr(ramo.condicao()),
                            cond ? "VERDADEIRO → ramo selecionado" : "FALSO → próximo ramo",
                            "CONDICAO"
                        ));
                    }
                    if (cond) {
                        yield avaliarInterno(ramo.resultado(), contexto, catalogo, passos);
                    }
                }
                yield avaliarInterno(c.senao(), contexto, catalogo, passos);
            }
            case Expr.Funcao f -> {
                Funcao funcao = catalogo.buscar(f.nome())
                    .orElseThrow(ErroDeCalculo.FuncaoInvalida::new);
                yield funcao.avaliarDecimalComTrilha(f, contexto, e -> avaliarInterno(e, contexto, catalogo, passos), passos);
            }
            default -> throw new ErroDeCalculo.ImpossivelAvaliar();
        };
    }

    public static String formatarExpr(Expr expr) {
        return switch (expr) {
            case Expr.Numero n -> formatarNumero(BigDecimal.valueOf(n.valor()));
            case Expr.Texto t -> "\"" + Expr.escaparTexto(t.valor()) + "\"";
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
            case Expr.Caso c -> "CASO " + c.ramos().stream()
                .map(q -> "QUANDO " + formatarExpr(q.condicao()) + " ENTAO " + formatarExpr(q.resultado()))
                .collect(Collectors.joining(" "))
                + " SENAO " + formatarExpr(c.senao()) + " FIM";
            case Expr.Funcao f -> f.nome().toUpperCase(Locale.ROOT) + "("
                + f.args().stream().map(AvaliadorDecimal::formatarExpr).collect(Collectors.joining(", "))
                + ")";
        };
    }

    public static String formatarNumero(BigDecimal num) {
        BigDecimal stripped = num.stripTrailingZeros();
        if (stripped.scale() < 0) {
            return stripped.setScale(0).toPlainString();
        }
        return stripped.toPlainString();
    }
}
