package com.gradeengine.engine.ast;

import com.gradeengine.api.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.interpreter.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.parser.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public sealed interface Expr {

    record Numero(double valor) implements Expr {}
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
    record Funcao(String nome, List<Expr> args) implements Expr {}

    static Optional<Funcao> asChamada(Expr expr) {
        if (expr instanceof Funcao funcao) {
            return Optional.of(funcao);
        }
        return Optional.empty();
    }

    static Set<String> variaveisReferenciadas(Expr expr) {
        Set<String> nomes = new LinkedHashSet<>();
        coletarVariaveis(expr, nomes, new java.util.HashSet<>());
        return nomes;
    }

    static void coletarVariaveis(Expr expr, Set<String> acumulador) {
        coletarVariaveis(expr, acumulador, new java.util.HashSet<>());
    }

    static void coletarVariaveis(Expr expr, Set<String> acumulador, Set<String> locais) {
        switch (expr) {
            case Numero n -> {}
            case Variavel v -> {
                if (!locais.contains(v.nome().toLowerCase(java.util.Locale.ROOT))) {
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
                Set<String> locaisBloco = new java.util.HashSet<>(locais);
                for (Atribuicao attr : b.declaracoes()) {
                    coletarVariaveis(attr.valor(), acumulador, locaisBloco);
                    locaisBloco.add(attr.nome().toLowerCase(java.util.Locale.ROOT));
                }
                coletarVariaveis(b.resultado(), acumulador, locaisBloco);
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
            case Funcao f -> {
                String argsStr = f.args().stream().map(Expr::descrever).collect(Collectors.joining(", "));
                String fnNome = f.nome().toLowerCase(java.util.Locale.ROOT);
                yield switch (fnNome) {
                    case "if", "se" -> f.nome() + "(" + descrever(f.args().get(0)) + ", " + descrever(f.args().get(1)) + ", " + descrever(f.args().get(2)) + ")";
                    default -> f.nome() + "(" + argsStr + ")";
                };
            }
        };
    }
}
