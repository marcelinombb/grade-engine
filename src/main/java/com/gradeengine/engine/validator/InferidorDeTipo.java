package com.gradeengine.engine.validator;

import com.gradeengine.engine.ast.Expr;
import com.gradeengine.engine.parser.ErroDeParse;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Inferidor estático do tipo de saída ({@link TipoValor#NUMERIC} ou {@link TipoValor#TEXT})
 * a partir da AST da fórmula, garantindo o invariante da v1: <b>texto só pode aparecer
 * como folha de retorno</b>.
 *
 * <h2>Regras de inferência</h2>
 * <ul>
 *   <li>{@code Numero}, {@code Variavel} &rarr; {@code NUMERIC}</li>
 *   <li>{@code Texto} &rarr; {@code TEXT}</li>
 *   <li>Operações aritméticas ({@code +}, {@code -}, {@code *}, {@code /}) &rarr; exigem
 *       ambos os operandos {@code NUMERIC}; produzem {@code NUMERIC}.</li>
 *   <li>Comparações ({@code >}, {@code <}, {@code >=}, {@code <=}, {@code =}, {@code !=}) &rarr;
 *       exigem ambos os operandos {@code NUMERIC}; produzem {@code NUMERIC}.</li>
 *   <li>Operadores lógicos ({@code E}, {@code OU}, {@code NAO}) &rarr; exigem subexpressões
 *       {@code NUMERIC}; produzem {@code NUMERIC}.</li>
 *   <li>{@code Bloco(declaracoes, resultado)} &rarr; cada {@code DEFINIR} exige valor
 *       {@code NUMERIC}; o tipo do bloco é o tipo de {@code resultado}.</li>
 *   <li>{@code SE(cond, a, b)} / {@code IF(cond, a, b)} &rarr; {@code cond} exige
 *       {@code NUMERIC}; {@code a} e {@code b} devem inferir o mesmo tipo, que passa a ser
 *       o tipo da expressão.</li>
 *   <li>Qualquer outra função &rarr; exige todos os argumentos {@code NUMERIC}; produz
 *       {@code NUMERIC}.</li>
 * </ul>
 *
 * <h2>Erros produzidos ({@link ErroDeParse.TipoInvalido})</h2>
 * <ul>
 *   <li>Mistura de texto e número nos ramos de {@code SE}:
 *       {@code "Os ramos de SE devem retornar o mesmo tipo (não é permitido misturar texto e número)"}</li>
 *   <li>Texto em operação aritmética: {@code "Operação aritmética exige valores numéricos"}</li>
 *   <li>Texto em comparação: {@code "Comparação exige valores numéricos"}</li>
 *   <li>Texto em operador lógico: {@code "Operação lógica exige expressão numérica ou de comparação"}</li>
 *   <li>Texto em {@code DEFINIR}: {@code "Declaração 'DEFINIR <nome>' exige valor numérico"}</li>
 *   <li>Texto em argumento de função não condicional:
 *       {@code "A função '<nome>' exige argumentos numéricos"}</li>
 * </ul>
 */
public final class InferidorDeTipo {

    private InferidorDeTipo() {
    }

    /**
     * Infere o tipo de saída da expressão e valida as restrições de contexto numérico.
     *
     * @param expr raiz ou subexpressão da AST
     * @return {@link TipoValor#NUMERIC} ou {@link TipoValor#TEXT}
     * @throws ErroDeParse.TipoInvalido caso algum ramo misture tipos ou use texto em contexto numérico
     */
    public static TipoValor inferir(Expr expr) throws ErroDeParse.TipoInvalido {
        return switch (expr) {
            case Expr.Numero n -> TipoValor.NUMERIC;
            case Expr.Variavel v -> TipoValor.NUMERIC;
            case Expr.Texto t -> TipoValor.TEXT;
            case Expr.Soma s -> exigirNumericoBinario(s.esquerda(), s.direita(), "Operação aritmética exige valores numéricos");
            case Expr.Subtracao s -> exigirNumericoBinario(s.esquerda(), s.direita(), "Operação aritmética exige valores numéricos");
            case Expr.Multiplicacao m -> exigirNumericoBinario(m.esquerda(), m.direita(), "Operação aritmética exige valores numéricos");
            case Expr.Divisao d -> exigirNumericoBinario(d.esquerda(), d.direita(), "Operação aritmética exige valores numéricos");
            case Expr.Maior m -> exigirNumericoBinario(m.esquerda(), m.direita(), "Comparação exige valores numéricos");
            case Expr.Menor m -> exigirNumericoBinario(m.esquerda(), m.direita(), "Comparação exige valores numéricos");
            case Expr.MaiorIgual m -> exigirNumericoBinario(m.esquerda(), m.direita(), "Comparação exige valores numéricos");
            case Expr.MenorIgual m -> exigirNumericoBinario(m.esquerda(), m.direita(), "Comparação exige valores numéricos");
            case Expr.Igual i -> exigirNumericoBinario(i.esquerda(), i.direita(), "Comparação exige valores numéricos");
            case Expr.Diferente d -> exigirNumericoBinario(d.esquerda(), d.direita(), "Comparação exige valores numéricos");
            case Expr.LogicoE e -> exigirNumericoBinario(e.esquerda(), e.direita(), "Operação lógica exige expressão numérica ou de comparação");
            case Expr.LogicoOu o -> exigirNumericoBinario(o.esquerda(), o.direita(), "Operação lógica exige expressão numérica ou de comparação");
            case Expr.LogicoNao n -> {
                if (inferir(n.expr()) != TipoValor.NUMERIC) {
                    throw new ErroDeParse.TipoInvalido("Operação lógica exige expressão numérica ou de comparação");
                }
                yield TipoValor.NUMERIC;
            }
            case Expr.Bloco b -> {
                for (Expr.Atribuicao attr : b.declaracoes()) {
                    if (inferir(attr.valor()) != TipoValor.NUMERIC) {
                        throw new ErroDeParse.TipoInvalido("Declaração 'DEFINIR " + attr.nome() + "' exige valor numérico");
                    }
                }
                yield inferir(b.resultado());
            }
            case Expr.Caso c -> {
                TipoValor tipoEsperado = null;
                for (Expr.Quando ramo : c.ramos()) {
                    if (inferir(ramo.condicao()) != TipoValor.NUMERIC) {
                        throw new ErroDeParse.TipoInvalido("Comparação exige valores numéricos");
                    }
                    TipoValor tipoRamo = inferir(ramo.resultado());
                    if (tipoEsperado == null) {
                        tipoEsperado = tipoRamo;
                    } else if (tipoRamo != tipoEsperado) {
                        throw new ErroDeParse.TipoInvalido(
                            "Os ramos de CASO devem retornar o mesmo tipo (não é permitido misturar texto e número)"
                        );
                    }
                }
                TipoValor tipoSenao = inferir(c.senao());
                if (tipoEsperado != null && tipoSenao != tipoEsperado) {
                    throw new ErroDeParse.TipoInvalido(
                        "Os ramos de CASO devem retornar o mesmo tipo (não é permitido misturar texto e número)"
                    );
                }
                yield tipoSenao;
            }
            case Expr.Funcao f -> inferirFuncao(f);
        };
    }

    /**
     * Coleta todos os literais textuais presentes na AST, preservando a ordem de aparição,
     * para verificação estática contra o catálogo de saídas permitidas.
     *
     * @param expr raiz da AST
     * @return conjunto ordenado com os textos literais encontrados
     */
    public static Set<String> coletarLiteraisTexto(Expr expr) {
        Set<String> literais = new LinkedHashSet<>();
        coletarLiterais(expr, literais);
        return Set.copyOf(literais);
    }

    private static TipoValor exigirNumericoBinario(Expr esq, Expr dir, String mensagemErro) throws ErroDeParse.TipoInvalido {
        if (inferir(esq) != TipoValor.NUMERIC || inferir(dir) != TipoValor.NUMERIC) {
            throw new ErroDeParse.TipoInvalido(mensagemErro);
        }
        return TipoValor.NUMERIC;
    }

    private static TipoValor inferirFuncao(Expr.Funcao f) throws ErroDeParse.TipoInvalido {
        String nome = f.nome().toLowerCase(Locale.ROOT);
        if ("se".equals(nome) || "if".equals(nome)) {
            if (inferir(f.args().get(0)) != TipoValor.NUMERIC) {
                throw new ErroDeParse.TipoInvalido("Comparação exige valores numéricos");
            }
            TipoValor ramoVerdadeiro = inferir(f.args().get(1));
            TipoValor ramoFalso = inferir(f.args().get(2));
            if (ramoVerdadeiro != ramoFalso) {
                throw new ErroDeParse.TipoInvalido(
                    "Os ramos de SE devem retornar o mesmo tipo (não é permitido misturar texto e número)"
                );
            }
            return ramoVerdadeiro;
        }

        for (Expr arg : f.args()) {
            if (inferir(arg) != TipoValor.NUMERIC) {
                throw new ErroDeParse.TipoInvalido("A função '" + f.nome() + "' exige argumentos numéricos");
            }
        }
        return TipoValor.NUMERIC;
    }

    private static void coletarLiterais(Expr expr, Set<String> acumulador) {
        switch (expr) {
            case Expr.Numero n -> {}
            case Expr.Variavel v -> {}
            case Expr.Texto t -> acumulador.add(t.valor());
            case Expr.Soma s -> { coletarLiterais(s.esquerda(), acumulador); coletarLiterais(s.direita(), acumulador); }
            case Expr.Subtracao s -> { coletarLiterais(s.esquerda(), acumulador); coletarLiterais(s.direita(), acumulador); }
            case Expr.Multiplicacao m -> { coletarLiterais(m.esquerda(), acumulador); coletarLiterais(m.direita(), acumulador); }
            case Expr.Divisao d -> { coletarLiterais(d.esquerda(), acumulador); coletarLiterais(d.direita(), acumulador); }
            case Expr.Maior m -> { coletarLiterais(m.esquerda(), acumulador); coletarLiterais(m.direita(), acumulador); }
            case Expr.Menor m -> { coletarLiterais(m.esquerda(), acumulador); coletarLiterais(m.direita(), acumulador); }
            case Expr.MaiorIgual m -> { coletarLiterais(m.esquerda(), acumulador); coletarLiterais(m.direita(), acumulador); }
            case Expr.MenorIgual m -> { coletarLiterais(m.esquerda(), acumulador); coletarLiterais(m.direita(), acumulador); }
            case Expr.Igual i -> { coletarLiterais(i.esquerda(), acumulador); coletarLiterais(i.direita(), acumulador); }
            case Expr.Diferente d -> { coletarLiterais(d.esquerda(), acumulador); coletarLiterais(d.direita(), acumulador); }
            case Expr.LogicoE e -> { coletarLiterais(e.esquerda(), acumulador); coletarLiterais(e.direita(), acumulador); }
            case Expr.LogicoOu o -> { coletarLiterais(o.esquerda(), acumulador); coletarLiterais(o.direita(), acumulador); }
            case Expr.LogicoNao n -> coletarLiterais(n.expr(), acumulador);
            case Expr.Bloco b -> {
                for (Expr.Atribuicao attr : b.declaracoes()) {
                    coletarLiterais(attr.valor(), acumulador);
                }
                coletarLiterais(b.resultado(), acumulador);
            }
            case Expr.Caso c -> {
                for (Expr.Quando ramo : c.ramos()) {
                    coletarLiterais(ramo.condicao(), acumulador);
                    coletarLiterais(ramo.resultado(), acumulador);
                }
                coletarLiterais(c.senao(), acumulador);
            }
            case Expr.Funcao f -> f.args().forEach(arg -> coletarLiterais(arg, acumulador));
        }
    }
}
