package com.gradeengine.engine.functions;

import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.interpreter.AvaliadorDecimal;
import com.gradeengine.engine.interpreter.ContextoDeCalculo;
import com.gradeengine.engine.interpreter.ErroDeCalculo;
import com.gradeengine.engine.interpreter.PassoDeCalculo;
import com.gradeengine.engine.parser.ErroDeParse;

import java.math.BigDecimal;
import java.util.List;

/**
 * Função DSL condicional {@code SE(condicao, valor_se_verdadeiro, valor_se_falso)}.
 *
 * <p><b>Aliases:</b> {@code IF}.</p>
 * <p><b>Sintaxe:</b> exige exatamente 3 argumentos, sendo o primeiro obrigatoriamente uma
 * expressão de comparação ({@code >}, {@code <}, {@code >=}, {@code <=}, {@code =}, {@code !})
 * ou lógica composta ({@code E}/{@code AND}, {@code OU}/{@code OR}).</p>
 * <p><b>Comportamento:</b> avalia a condição com <i>short-circuit</i> e executa apenas o ramo
 * selecionado (avaliação preguiçosa), permitindo aninhamento arbitrário.</p>
 *
 * <p><b>Exemplo:</b> {@code SE(MEDIA(N1, N2) >= 6 E FREQ >= 75, MEDIA(N1, N2), 0)}.</p>
 */
public final class FuncaoSe implements Funcao {

    @Override
    public String nome() {
        return "se";
    }

    @Override
    public List<String> aliases() {
        return List.of("if");
    }

    @Override
    public int aridadeMinima() {
        return 3;
    }

    @Override
    public int aridadeMaxima() {
        return 3;
    }

    @Override
    public String descricao() {
        return "Avalia uma condição lógica e retorna o segundo ou terceiro argumento.";
    }

    @Override
    public void validarParse(List<Expr> args) throws ErroDeParse {
        Funcao.super.validarParse(args);
        if (!Expr.isComparacao(args.get(0))) {
            throw new ErroDeParse.ArgumentoInvalido("O primeiro argumento deve ser uma comparação");
        }
    }

    @Override
    public BigDecimal avaliarDecimal(List<Expr> args, ContextoDeCalculo contexto, StepDecimal step) throws ErroDeCalculo {
        boolean condicao = avaliarCondicaoDecimal(args.get(0), step);
        return condicao ? step.avaliar(args.get(1)) : step.avaliar(args.get(2));
    }

    @Override
    public BigDecimal avaliarDecimalComTrilha(
        Expr.Funcao chamada,
        ContextoDeCalculo contexto,
        StepDecimal step,
        List<PassoDeCalculo> passos
    ) throws ErroDeCalculo {
        List<Expr> args = chamada.args();
        boolean condicao = avaliarCondicaoDecimal(args.get(0), step);
        if (passos != null) {
            passos.add(new PassoDeCalculo(
                "Condição: " + AvaliadorDecimal.formatarExpr(args.get(0)),
                condicao ? "VERDADEIRO → ramo verdadeiro" : "FALSO → ramo falso",
                "CONDICAO"
            ));
        }
        return condicao ? step.avaliar(args.get(1)) : step.avaliar(args.get(2));
    }

    @Override
    public double avaliarDouble(List<Expr> args, ContextoDeCalculo contexto, StepDouble step) throws ErroDeCalculo {
        boolean condicao = avaliarCondicaoDouble(args.get(0), step);
        return condicao ? step.avaliar(args.get(1)) : step.avaliar(args.get(2));
    }

    private boolean avaliarCondicaoDecimal(Expr condExpr, StepDecimal step) throws ErroDeCalculo {
        return switch (condExpr) {
            case Expr.Maior m -> step.avaliar(m.esquerda()).compareTo(step.avaliar(m.direita())) > 0;
            case Expr.MaiorIgual m -> step.avaliar(m.esquerda()).compareTo(step.avaliar(m.direita())) >= 0;
            case Expr.Menor m -> step.avaliar(m.esquerda()).compareTo(step.avaliar(m.direita())) < 0;
            case Expr.MenorIgual m -> step.avaliar(m.esquerda()).compareTo(step.avaliar(m.direita())) <= 0;
            case Expr.Igual i -> step.avaliar(i.esquerda()).compareTo(step.avaliar(i.direita())) == 0;
            case Expr.Diferente d -> step.avaliar(d.esquerda()).compareTo(step.avaliar(d.direita())) != 0;
            case Expr.LogicoE e -> avaliarCondicaoDecimal(e.esquerda(), step) && avaliarCondicaoDecimal(e.direita(), step);
            case Expr.LogicoOu o -> avaliarCondicaoDecimal(o.esquerda(), step) || avaliarCondicaoDecimal(o.direita(), step);
            case Expr.LogicoNao n -> !avaliarCondicaoDecimal(n.expr(), step);
            default -> throw new ErroDeCalculo.FuncaoInvalida();
        };
    }

    private boolean avaliarCondicaoDouble(Expr condExpr, StepDouble step) throws ErroDeCalculo {
        return switch (condExpr) {
            case Expr.Maior m -> step.avaliar(m.esquerda()) > step.avaliar(m.direita());
            case Expr.MaiorIgual m -> step.avaliar(m.esquerda()) >= step.avaliar(m.direita());
            case Expr.Menor m -> step.avaliar(m.esquerda()) < step.avaliar(m.direita());
            case Expr.MenorIgual m -> step.avaliar(m.esquerda()) <= step.avaliar(m.direita());
            case Expr.Igual i -> step.avaliar(i.esquerda()) == step.avaliar(i.direita());
            case Expr.Diferente d -> step.avaliar(d.esquerda()) != step.avaliar(d.direita());
            case Expr.LogicoE e -> avaliarCondicaoDouble(e.esquerda(), step) && avaliarCondicaoDouble(e.direita(), step);
            case Expr.LogicoOu o -> avaliarCondicaoDouble(o.esquerda(), step) || avaliarCondicaoDouble(o.direita(), step);
            case Expr.LogicoNao n -> !avaliarCondicaoDouble(n.expr(), step);
            default -> throw new ErroDeCalculo.FuncaoInvalida();
        };
    }
}
