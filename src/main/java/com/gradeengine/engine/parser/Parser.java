package com.gradeengine.engine.parser;

import com.gradeengine.api.*;
import com.gradeengine.engine.ast.*;
import com.gradeengine.engine.functions.*;
import com.gradeengine.engine.interpreter.*;
import com.gradeengine.engine.io.*;
import com.gradeengine.engine.lexer.*;
import com.gradeengine.engine.validator.*;
import com.gradeengine.formula.application.*;
import com.gradeengine.formula.config.*;
import com.gradeengine.formula.domain.*;
import com.gradeengine.formula.infrastructure.persistence.*;


import java.util.ArrayList;
import java.util.List;

public final class Parser {

    private static final int PROFUNDIDADE_MAXIMA = 200;

    private final List<Token> tokens;
    private final CatalogoDeFuncoes catalogo;
    private int cursor = 0;
    private int profundidadeAtual = 0;
    public Parser(List<Token> tokens) {
        this(tokens, CatalogoDeFuncoes.padrao());
    }
    public Parser(List<Token> tokens, CatalogoDeFuncoes catalogo) {
        this.tokens = tokens;
        this.catalogo = catalogo != null ? catalogo : CatalogoDeFuncoes.padrao();
    }

    public Expr parse() throws ErroDeParse {
        Expr expr = logicaOu();
        if (aindaFaltamTokens()) {
            throw new ErroDeParse.ExpressaoInvalida();
        }
        return expr;
    }

    private Expr fator() throws ErroDeParse {
        profundidadeAtual++;
        if (profundidadeAtual > PROFUNDIDADE_MAXIMA) {
            throw new ErroDeParse.ProfundidadeExcedida(PROFUNDIDADE_MAXIMA);
        }
        try {
            return fatorSemLimite();
        } finally {
            profundidadeAtual--;
        }
    }

    private Expr fatorSemLimite() throws ErroDeParse {
        Token atual = peek();
        if (atual == null) {
            throw new ErroDeParse.ExpressaoInvalida();
        }

        if (atual.is(TipoToken.NUMERO)) {
            advance();
            return new Expr.Numero(atual.valorNumero());
        }

        if (atual.is(TipoToken.IDENTIFICADOR)) {
            advance();
            String nome = atual.texto();
            Token proximo = peek();

            if (proximo != null && proximo.is(TipoToken.PARENTESE_ESQ)) {
                String nomeNormalizado = nome.toLowerCase(java.util.Locale.ROOT);
                Funcao funcao = catalogo.buscar(nomeNormalizado)
                    .orElseThrow(() -> new ErroDeParse.FuncaoInvalida(nome));

                Expr.Funcao chamada = consumeFunction(nomeNormalizado);
                funcao.validarParse(chamada.args());
                return chamada;
            }

            return new Expr.Variavel(nome);
        }

        if (atual.is(TipoToken.PARENTESE_ESQ)) {
            advance();
            Expr expr = logicaOu();
            Token fechamento = peek();
            if (fechamento != null && fechamento.is(TipoToken.PARENTESE_DIR)) {
                advance();
                return expr;
            }
            throw new ErroDeParse.ParenteseNaoFechado();
        }

        throw new ErroDeParse.ExpressaoInvalida();
    }

    private Expr expressao() throws ErroDeParse {
        Expr esquerda = termo();

        while (true) {
            Token atual = peek();
            if (atual == null) break;

            if (atual.is(TipoToken.MAIS)) {
                advance();
                esquerda = new Expr.Soma(esquerda, termo());
            } else if (atual.is(TipoToken.MENOS)) {
                advance();
                esquerda = new Expr.Subtracao(esquerda, termo());
            } else {
                break;
            }
        }

        return esquerda;
    }

    private Expr logicaOu() throws ErroDeParse {
        Expr esquerda = logicaE();

        while (true) {
            Token atual = peek();
            if (atual != null && atual.is(TipoToken.OU)) {
                advance();
                esquerda = new Expr.LogicoOu(esquerda, logicaE());
            } else {
                break;
            }
        }

        return esquerda;
    }

    private Expr logicaE() throws ErroDeParse {
        Expr esquerda = comparacao();

        while (true) {
            Token atual = peek();
            if (atual != null && atual.is(TipoToken.E)) {
                advance();
                esquerda = new Expr.LogicoE(esquerda, comparacao());
            } else {
                break;
            }
        }

        return esquerda;
    }

    private Expr comparacao() throws ErroDeParse {
        Expr esquerda = expressao();
        Token atual = peek();

        if (atual == null) {
            return esquerda;
        }

        return switch (atual.tipo()) {
            case MAIOR -> {
                advance();
                yield new Expr.Maior(esquerda, expressao());
            }
            case MENOR -> {
                advance();
                yield new Expr.Menor(esquerda, expressao());
            }
            case MAIOR_IGUAL -> {
                advance();
                yield new Expr.MaiorIgual(esquerda, expressao());
            }
            case MENOR_IGUAL -> {
                advance();
                yield new Expr.MenorIgual(esquerda, expressao());
            }
            case IGUAL -> {
                advance();
                yield new Expr.Igual(esquerda, expressao());
            }
            case DIFERENTE -> {
                advance();
                yield new Expr.Diferente(esquerda, expressao());
            }
            default -> esquerda;
        };
    }

    private Expr termo() throws ErroDeParse {
        Expr esquerda = fator();

        while (true) {
            Token atual = peek();
            if (atual == null) break;

            if (atual.is(TipoToken.ASTERISCO)) {
                advance();
                esquerda = new Expr.Multiplicacao(esquerda, fator());
            } else if (atual.is(TipoToken.BARRA)) {
                advance();
                esquerda = new Expr.Divisao(esquerda, fator());
            } else {
                break;
            }
        }

        return esquerda;
    }

    boolean aindaFaltamTokens() {
        return cursor < tokens.size();
    }

    private Expr.Funcao consumeFunction(String nome) throws ErroDeParse {
        List<Expr> params = new ArrayList<>();
        advance(); // consome o '('

        Token atual = peek();
        if (atual != null && atual.is(TipoToken.PARENTESE_DIR)) {
            advance();
            return new Expr.Funcao(nome, params);
        }

        while (true) {
            params.add(logicaOu());

            Token separador = peek();
            if (separador != null && separador.is(TipoToken.VIRGULA)) {
                advance();
                continue;
            }
            if (separador != null && separador.is(TipoToken.PARENTESE_DIR)) {
                advance();
                break;
            }
            throw new ErroDeParse.ParenteseNaoFechado();
        }

        return new Expr.Funcao(nome, params);
    }

    Token peek() {
        if (cursor >= tokens.size()) {
            return null;
        }
        return tokens.get(cursor);
    }

    Token advance() {
        if (cursor >= tokens.size()) {
            return null;
        }
        return tokens.get(cursor++);
    }
}
