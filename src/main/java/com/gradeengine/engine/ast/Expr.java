package com.gradeengine.engine.ast;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public sealed interface Expr {

    record Numero(double valor) implements Expr {}
    record Texto(String valor) implements Expr {
        public Texto {
            Objects.requireNonNull(valor, "valor não pode ser nulo");
        }
    }
    record Variavel(String nome) implements Expr {}
    record Soma(Expr esquerda, Expr direita) implements Expr {}
    record Subtracao(Expr esquerda, Expr direita) implements Expr {}
    record Multiplicacao(Expr esquerda, Expr direita) implements Expr {}
    record Divisao(Expr esquerda, Expr direita) implements Expr {}
    record Maior(Expr esquerda, Expr direita) implements Expr {}
    record Menor(Expr esquerda, Expr direita) implements Expr {}
    record Igual(Expr esquerda, Expr direita) implements Expr {}
    record Diferente(Expr esquerda, Expr direita) implements Expr {}
    record MaiorIgual(Expr esquerda, Expr direita) implements Expr {}
    record MenorIgual(Expr esquerda, Expr direita) implements Expr {}
    record LogicoE(Expr esquerda, Expr direita) implements Expr {}
    record LogicoOu(Expr esquerda, Expr direita) implements Expr {}
    record LogicoNao(Expr expr) implements Expr {}
    record Atribuicao(String nome, Expr valor) {}
    record Bloco(List<Atribuicao> declaracoes, Expr resultado) implements Expr {}
    record Quando(Expr condicao, Expr resultado) {}
    record Caso(List<Quando> ramos, Expr senao) implements Expr {}
    record Funcao(String nome, List<Expr> args) implements Expr {}

    static Optional<Funcao> asChamada(Expr expr) {
        if (expr instanceof Funcao funcao) {
            return Optional.of(funcao);
        }
        return Optional.empty();
    }

    static Set<String> variaveisReferenciadas(Expr expr) {
        Set<String> nomes = new LinkedHashSet<>();
        coletarVariaveis(expr, nomes, new HashSet<>());
        return nomes;
    }

    static void coletarVariaveis(Expr expr, Set<String> acumulador) {
        coletarVariaveis(expr, acumulador, new HashSet<>());
    }

    static String escaparTexto(String valor) {
        return valor.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    static void coletarVariaveis(Expr expr, Set<String> acumulador, Set<String> locais) {
        switch (expr) {
            case Numero n -> {}
            case Texto t -> {}
            case Variavel v -> {
                if (!locais.contains(v.nome().toLowerCase(Locale.ROOT))) {
                    acumulador.add(v.nome());
                }
            }
            case Soma e -> { coletarVariaveis(e.esquerda(), acumulador, locais); coletarVariaveis(e.direita(), acumulador, locais); }
            case Subtracao e -> { coletarVariaveis(e.esquerda(), acumulador, locais); coletarVariaveis(e.direita(), acumulador, locais); }
            case Multiplicacao e -> { coletarVariaveis(e.esquerda(), acumulador, locais); coletarVariaveis(e.direita(), acumulador, locais); }
            case Divisao e -> { coletarVariaveis(e.esquerda(), acumulador, locais); coletarVariaveis(e.direita(), acumulador, locais); }
            case Maior e -> { coletarVariaveis(e.esquerda(), acumulador, locais); coletarVariaveis(e.direita(), acumulador, locais); }
            case Menor e -> { coletarVariaveis(e.esquerda(), acumulador, locais); coletarVariaveis(e.direita(), acumulador, locais); }
            case Igual e -> { coletarVariaveis(e.esquerda(), acumulador, locais); coletarVariaveis(e.direita(), acumulador, locais); }
            case Diferente e -> { coletarVariaveis(e.esquerda(), acumulador, locais); coletarVariaveis(e.direita(), acumulador, locais); }
            case MaiorIgual e -> { coletarVariaveis(e.esquerda(), acumulador, locais); coletarVariaveis(e.direita(), acumulador, locais); }
            case MenorIgual e -> { coletarVariaveis(e.esquerda(), acumulador, locais); coletarVariaveis(e.direita(), acumulador, locais); }
            case LogicoE e -> { coletarVariaveis(e.esquerda(), acumulador, locais); coletarVariaveis(e.direita(), acumulador, locais); }
            case LogicoOu e -> { coletarVariaveis(e.esquerda(), acumulador, locais); coletarVariaveis(e.direita(), acumulador, locais); }
            case LogicoNao n -> coletarVariaveis(n.expr(), acumulador, locais);
            case Bloco b -> {
                Set<String> locaisBloco = new HashSet<>(locais);
                for (Atribuicao attr : b.declaracoes()) {
                    coletarVariaveis(attr.valor(), acumulador, locaisBloco);
                    locaisBloco.add(attr.nome().toLowerCase(Locale.ROOT));
                }
                coletarVariaveis(b.resultado(), acumulador, locaisBloco);
            }
            case Caso c -> {
                for (Quando q : c.ramos()) {
                    coletarVariaveis(q.condicao(), acumulador, locais);
                    coletarVariaveis(q.resultado(), acumulador, locais);
                }
                coletarVariaveis(c.senao(), acumulador, locais);
            }
            case Funcao f -> f.args().forEach(arg -> coletarVariaveis(arg, acumulador, locais));
        }
    }

    static boolean isComparacao(Expr expr) {
        return switch (expr) {
            case Maior m -> true;
            case Menor m -> true;
            case MaiorIgual m -> true;
            case MenorIgual m -> true;
            case Igual i -> true;
            case Diferente d -> true;
            case LogicoE e -> isComparacao(e.esquerda()) && isComparacao(e.direita());
            case LogicoOu o -> isComparacao(o.esquerda()) && isComparacao(o.direita());
            case LogicoNao n -> isComparacao(n.expr());
            default -> false;
        };
    }

    static String descrever(Expr expr) {
        return switch (expr) {
            case Numero n -> "Número: " + n.valor();
            case Texto t -> "Texto: \"" + escaparTexto(t.valor()) + "\"";
            case Variavel v -> "Variável: " + v.nome();
            case Soma s -> descrever(s.esquerda()) + " + " + descrever(s.direita());
            case Subtracao s -> descrever(s.esquerda()) + " - " + descrever(s.direita());
            case Multiplicacao m -> descrever(m.esquerda()) + " * " + descrever(m.direita());
            case Divisao d -> descrever(d.esquerda()) + " / " + descrever(d.direita());
            case Maior m -> descrever(m.esquerda()) + " > " + descrever(m.direita());
            case Menor m -> descrever(m.esquerda()) + " < " + descrever(m.direita());
            case MaiorIgual m -> descrever(m.esquerda()) + " >= " + descrever(m.direita());
            case MenorIgual m -> descrever(m.esquerda()) + " <= " + descrever(m.direita());
            case Igual i -> descrever(i.esquerda()) + " == " + descrever(i.direita());
            case Diferente d -> descrever(d.esquerda()) + " != " + descrever(d.direita());
            case LogicoE e -> descrever(e.esquerda()) + " E " + descrever(e.direita());
            case LogicoOu o -> descrever(o.esquerda()) + " OU " + descrever(o.direita());
            case LogicoNao n -> "NAO (" + descrever(n.expr()) + ")";
            case Bloco b -> {
                String decls = b.declaracoes().stream()
                    .map(a -> "DEFINIR " + a.nome() + " = " + descrever(a.valor()))
                    .collect(Collectors.joining("; "));
                yield decls + "; " + descrever(b.resultado());
            }
            case Caso c -> {
                String quandoStr = c.ramos().stream()
                    .map(q -> "QUANDO " + descrever(q.condicao()) + " ENTAO " + descrever(q.resultado()))
                    .collect(Collectors.joining(" "));
                yield "CASO " + quandoStr + " SENAO " + descrever(c.senao()) + " FIM";
            }
            case Funcao f -> {
                String argsStr = f.args().stream().map(Expr::descrever).collect(Collectors.joining(", "));
                String fnNome = f.nome().toLowerCase(Locale.ROOT);
                yield switch (fnNome) {
                    case "if", "se" -> f.nome() + "(" + descrever(f.args().get(0)) + ", " + descrever(f.args().get(1)) + ", " + descrever(f.args().get(2)) + ")";
                    default -> f.nome() + "(" + argsStr + ")";
                };
            }
        };
    }
}
