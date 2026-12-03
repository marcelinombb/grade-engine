package com.gradeengine.engine.interpreter;

import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.functions.CatalogoDeFuncoes;
import com.gradeengine.engine.parser.ErroDeParse;
import com.gradeengine.engine.validator.InferidorDeTipo;
import com.gradeengine.engine.validator.TipoValor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Avaliador unificado do motor que suporta tanto fórmulas numéricas (delegando integralmente
 * ao {@link AvaliadorDecimal}) quanto fórmulas categóricas (avaliando condições e blocos
 * {@code DEFINIR} em {@code BigDecimal} com curto-circuito entre ramos e retornando o literal
 * textual exato sem aplicar arredondamento).
 */
public final class AvaliadorFormula {

    private AvaliadorFormula() {
    }

    public static ValorFormula avaliar(
        Expr expr,
        ContextoDeCalculo contexto,
        PoliticaArredondamento politica,
        CatalogoDeFuncoes catalogo
    ) throws ErroDeCalculo {
        TipoValor tipo = inferirTipoSeguro(expr);
        if (tipo == TipoValor.NUMERIC) {
            return new ValorFormula.ValorDecimal(AvaliadorDecimal.avaliar(expr, contexto, politica, catalogo));
        }
        String texto = avaliarCategorico(expr, contexto, catalogo, null);
        return new ValorFormula.ValorTexto(texto);
    }

    public static ResultadoAvaliacao avaliarComTrilha(
        Expr expr,
        ContextoDeCalculo contexto,
        PoliticaArredondamento politica,
        CatalogoDeFuncoes catalogo
    ) throws ErroDeCalculo {
        TipoValor tipo = inferirTipoSeguro(expr);
        if (tipo == TipoValor.NUMERIC) {
            ResultadoSimulacao sim = AvaliadorDecimal.avaliarComTrilha(expr, contexto, politica, catalogo);
            return new ResultadoAvaliacao(new ValorFormula.ValorDecimal(sim.resultado()), sim.passos());
        }
        List<PassoDeCalculo> passos = new ArrayList<>();
        String texto = avaliarCategorico(expr, contexto, catalogo, passos);
        return new ResultadoAvaliacao(new ValorFormula.ValorTexto(texto), List.copyOf(passos));
    }

    private static TipoValor inferirTipoSeguro(Expr expr) throws ErroDeCalculo {
        try {
            return InferidorDeTipo.inferir(expr);
        } catch (ErroDeParse.TipoInvalido e) {
            throw new ErroDeCalculo.TipoDeSaidaIncompativel(e.getMessage());
        }
    }

    private static String avaliarCategorico(
        Expr expr,
        ContextoDeCalculo contexto,
        CatalogoDeFuncoes catalogo,
        List<PassoDeCalculo> passos
    ) throws ErroDeCalculo {
        return switch (expr) {
            case Expr.Texto t -> {
                if (passos != null) {
                    passos.add(new PassoDeCalculo(
                        "Retorno",
                        "\"" + Expr.escaparTexto(t.valor()) + "\"",
                        "RETORNO"
                    ));
                }
                yield t.valor();
            }
            case Expr.Bloco b -> {
                ContextoDeCalculo ctxLocal = contexto.copia();
                for (Expr.Atribuicao attr : b.declaracoes()) {
                    BigDecimal val = AvaliadorDecimal.avaliarInterno(attr.valor(), ctxLocal, catalogo, passos);
                    ctxLocal.adicionar(attr.nome(), val);
                    if (passos != null) {
                        passos.add(new PassoDeCalculo(
                            "DEFINIR " + attr.nome() + " = " + AvaliadorDecimal.formatarExpr(attr.valor()),
                            AvaliadorDecimal.formatarNumero(val),
                            "VARIAVEL"
                        ));
                    }
                }
                yield avaliarCategorico(b.resultado(), ctxLocal, catalogo, passos);
            }
            case Expr.Caso c -> {
                for (Expr.Quando ramo : c.ramos()) {
                    boolean cond = AvaliadorCondicao.avaliar(
                        ramo.condicao(),
                        sub -> AvaliadorDecimal.avaliarInterno(sub, contexto, catalogo, passos)
                    );
                    if (passos != null) {
                        passos.add(new PassoDeCalculo(
                            "Quando: " + AvaliadorDecimal.formatarExpr(ramo.condicao()),
                            cond ? "VERDADEIRO → ramo selecionado" : "FALSO → próximo ramo",
                            "CONDICAO"
                        ));
                    }
                    if (cond) {
                        yield avaliarCategorico(ramo.resultado(), contexto, catalogo, passos);
                    }
                }
                yield avaliarCategorico(c.senao(), contexto, catalogo, passos);
            }
            case Expr.Funcao f -> {
                String nome = f.nome().toLowerCase(Locale.ROOT);
                if (!"se".equals(nome) && !"if".equals(nome)) {
                    throw new ErroDeCalculo.TipoDeSaidaIncompativel();
                }
                boolean condicao = AvaliadorCondicao.avaliar(
                    f.args().get(0),
                    sub -> AvaliadorDecimal.avaliarInterno(sub, contexto, catalogo, passos)
                );
                if (passos != null) {
                    passos.add(new PassoDeCalculo(
                        "Condição: " + AvaliadorDecimal.formatarExpr(f.args().get(0)),
                        condicao ? "VERDADEIRO → ramo verdadeiro" : "FALSO → ramo falso",
                        "CONDICAO"
                    ));
                }
                Expr ramoEscolhido = condicao ? f.args().get(1) : f.args().get(2);
                yield avaliarCategorico(ramoEscolhido, contexto, catalogo, passos);
            }
            default -> throw new ErroDeCalculo.TipoDeSaidaIncompativel();
        };
    }
}
